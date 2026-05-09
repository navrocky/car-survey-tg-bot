package bot.handlers

import bot.BotContext
import bot.BotStep
import bot.Keyboards
import dev.shivathapaa.logger.api.LoggerFactory
import telegram.InlineKeyboard
import telegram.InlineButton
import telegram.TgCallbackQuery
import telegram.TgMessage

class AdminHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("AdminHandler")

    // /admin в личке: верхнеуровневое меню
    suspend fun handleAdmin(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        logger.debug { "<51f8a3c6> Admin panel requested user=$userId" }
        ctx.tg.sendMessage(
            chatId = userId,
            text = "👤 Панель администратора:",
            markup = Keyboards.adminTopMenu(ctx.isSuperAdmin(userId)),
        )
    }

    // Callback: вернуться в верхнеуровневое меню
    suspend fun onAdminTop(cb: TgCallbackQuery) {
        val userId = cb.from.id
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "👤 Панель администратора:",
            markup = Keyboards.adminTopMenu(ctx.isSuperAdmin(userId)),
        )
    }

    // Callback: список групп
    suspend fun onMyGroups(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val allChats = ctx.chatRepo.findAll()
        val adminChats = allChats.filter { chat ->
            runCatching { ctx.tg.getChatMember(chat.id, userId).isAdmin }.getOrDefault(false)
        }
        ctx.tg.answerCallbackQuery(cb.id)
        if (adminChats.isEmpty()) {
            ctx.tg.editMessageText(
                chatId = userId,
                messageId = cb.message!!.messageId,
                text = "⚠️ Ты не являешься администратором ни одного настроенного чата.\n" +
                    "Добавь бота в группу и выполни /setup.",
                markup = Keyboards.adminTopMenu(ctx.isSuperAdmin(userId)),
            )
            return
        }
        val pairs = adminChats.map { chat ->
            val model = ctx.carModelRepo.findById(chat.carModelId)
            chat.id to "${chat.title ?: "Чат ${chat.id}"} (${model?.name ?: "?"})"
        }
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "🚗 Твои группы — выбери для управления:",
            markup = Keyboards.chatList(pairs),
        )
    }

    // Callback: admin выбрал группу
    suspend fun onChatSelected(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val chat = ctx.chatRepo.findById(chatId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Чат не найден"); return
        }
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val activeRollCall = ctx.rollCallRepo.findActive(chatId)
        val rollCallStatus = if (activeRollCall != null) " (перекличка активна)" else ""
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "<b>${chat.title ?: "Чат"}</b> — ${model?.name ?: "?"}$rollCallStatus",
            markup = Keyboards.adminChatMenu(chatId),
        )
    }

    // Callback: начать перекличку
    suspend fun onRollCall(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val existing = ctx.rollCallRepo.findActive(chatId)
        if (existing != null) {
            ctx.tg.answerCallbackQuery(cb.id, "⚠️ Перекличка уже активна!", showAlert = true)
            ctx.tg.editMessageText(
                chatId = userId,
                messageId = cb.message!!.messageId,
                text = "Перекличка уже активна. Завершить и начать новую?",
                markup = InlineKeyboard(listOf(
                    listOf(
                        InlineButton("✅ Завершить и начать", callbackData = "rollcall_restart:$chatId"),
                        InlineButton("❌ Отмена", callbackData = "admin_chat:$chatId"),
                    ),
                )),
            )
            return
        }
        ctx.tg.answerCallbackQuery(cb.id)
        startRollCall(userId, cb.message!!.messageId, chatId)
    }

    // Callback: перезапуск переклички
    suspend fun onRollCallRestart(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val existing = ctx.rollCallRepo.findActive(chatId)
        if (existing != null) {
            existing.messageId?.let { msgId ->
                runCatching { ctx.tg.editMessageText(chatId, msgId, "📋 Перекличка завершена ✓") }
                runCatching { ctx.tg.unpinChatMessage(chatId, msgId) }
            }
            ctx.rollCallRepo.close(existing.id)
        }
        ctx.tg.answerCallbackQuery(cb.id)
        startRollCall(userId, cb.message!!.messageId, chatId)
    }

    private suspend fun startRollCall(adminPrivateChatId: Long, editMessageId: Int, chatId: Long) {
        val chat = ctx.chatRepo.findById(chatId) ?: return
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val modelName = model?.name ?: "автомобиль"
        logger.info { "<8e1b4d92> Roll call started chat=$chatId model=$modelName" }
        val rollCallId = ctx.rollCallRepo.create(chatId)

        val rollCallMsg = ctx.tg.sendMessage(
            chatId = chatId,
            text = "📋 <b>Перекличка владельцев $modelName!</b>\n\n" +
                "Напиши /checkin чтобы зарегистрировать свой автомобиль.",
        )
        ctx.rollCallRepo.setMessageId(rollCallId, rollCallMsg.messageId)
        runCatching { ctx.tg.pinChatMessage(chatId, rollCallMsg.messageId) }

        ctx.tg.editMessageText(
            chatId = adminPrivateChatId,
            messageId = editMessageId,
            text = "✅ Перекличка запущена! Сообщение закреплено в группе.",
            markup = Keyboards.adminChatMenu(chatId),
        )
    }

    // Callback: завершить перекличку
    suspend fun onEndRollCall(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val existing = ctx.rollCallRepo.findActive(chatId)
        if (existing == null) {
            ctx.tg.answerCallbackQuery(cb.id, "Нет активной переклички.", showAlert = true)
            return
        }
        existing.messageId?.let { msgId ->
            val count = ctx.ownerRepo.countByModel(ctx.chatRepo.findById(chatId)!!.carModelId)
            logger.info { "<0a6f3c57> Roll call ended chat=$chatId total=$count participants" }
            runCatching { ctx.tg.editMessageText(chatId, msgId, "📋 Перекличка завершена ✓\nВсего: $count участников.") }
            runCatching { ctx.tg.unpinChatMessage(chatId, msgId) }
        }
        ctx.rollCallRepo.close(existing.id)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✅ Перекличка завершена.",
            markup = Keyboards.adminChatMenu(chatId),
        )
    }

    // ───────── Комплектации ─────────

    // Callback: меню управления комплектациями — список как кнопки
    suspend fun onModsMenu(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val chat = ctx.chatRepo.findById(chatId) ?: return
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val mods = ctx.modRepo.findByModel(chat.carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "⚙️ Комплектации <b>${model?.name ?: "?"}</b>:",
            markup = Keyboards.modsMenu(mods, chatId),
        )
    }

    // Callback: выбрана конкретная комплектация → показать действия
    suspend fun onModAction(cb: TgCallbackQuery, chatId: Long, modId: Long) {
        val userId = cb.from.id
        val mod = ctx.modRepo.findById(modId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Комплектация не найдена"); return
        }
        val ownersCount = ctx.ownerRepo.countByModification(modId)
        val canEdit = ctx.isSuperAdmin(userId) || ownersCount == 0L
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "⚙️ <b>${mod.name}</b>\nВладельцев с этой комплектацией: $ownersCount",
            markup = Keyboards.modActions(chatId, modId, canEdit),
        )
    }

    // Callback: добавить комплектацию
    suspend fun onModAdd(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val chat = ctx.chatRepo.findById(chatId) ?: return
        ctx.state.set(userId, BotStep.AwaitNewModName(chat.carModelId, chatId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи название новой комплектации:",
        )
    }

    // Callback: переименовать комплектацию
    suspend fun onModRename(cb: TgCallbackQuery, chatId: Long, modId: Long) {
        val userId = cb.from.id
        val mod = ctx.modRepo.findById(modId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Комплектация не найдена"); return
        }
        val ownersCount = ctx.ownerRepo.countByModification(modId)
        if (!ctx.isSuperAdmin(userId) && ownersCount > 0) {
            ctx.tg.answerCallbackQuery(cb.id, "🔒 Комплектация используется — только суперадмин", showAlert = true)
            return
        }
        val chat = ctx.chatRepo.findById(chatId) ?: return
        ctx.state.set(userId, BotStep.AwaitRenameModification(modId, chat.carModelId, chatId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи новое название для <b>${mod.name}</b>:",
        )
    }

    // Callback: удалить комплектацию
    suspend fun onModDel(cb: TgCallbackQuery, chatId: Long, modId: Long) {
        val mod = ctx.modRepo.findById(modId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Комплектация не найдена"); return
        }
        val ownersCount = ctx.ownerRepo.countByModification(modId)
        if (!ctx.isSuperAdmin(cb.from.id) && ownersCount > 0) {
            ctx.tg.answerCallbackQuery(cb.id, "🔒 Комплектация используется — только суперадмин может удалить", showAlert = true)
            return
        }
        logger.info { "<4e9c1a30> Modification deleted by user=${cb.from.id} modId=$modId name=${mod.name} chat=$chatId owners=$ownersCount" }
        ctx.modRepo.delete(modId)
        ctx.tg.answerCallbackQuery(cb.id, "Удалено ✓")
        onModsMenu(cb, chatId)
    }

    // Текстовый ввод: новое название комплектации (rename)
    suspend fun handleModRenameText(msg: TgMessage, modId: Long, carModelId: Long, chatId: Long) {
        val userId = msg.from?.id ?: return
        val name = msg.text?.trim() ?: return
        logger.info { "<b3d8f012> Modification renamed id=$modId new_name=$name by user=$userId" }
        ctx.modRepo.rename(modId, name)
        ctx.tg.sendMessage(chatId = userId, text = "✅ Комплектация переименована в <b>$name</b>.")
    }

    // Текстовый ввод: название новой комплектации
    suspend fun handleNewModNameText(msg: TgMessage, carModelId: Long, chatId: Long) {
        val userId = msg.from?.id ?: return
        val name = msg.text?.trim() ?: return
        logger.info { "<d7b2e894> New modification added by user=$userId model=$carModelId name=$name" }
        ctx.modRepo.insert(carModelId, name)
        val model = ctx.carModelRepo.findById(carModelId)
        ctx.tg.sendMessage(
            chatId = userId,
            text = "✅ Комплектация <b>$name</b> добавлена для ${model?.name ?: "?"}.",
        )
    }

    // ───────── Модели авто ─────────

    // Callback: список моделей авто
    suspend fun onCarModelsMenu(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val models = ctx.carModelRepo.findAll()
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "📋 Модели авто (${models.size}):",
            markup = Keyboards.carModelList(models),
        )
    }

    // Callback: действия с конкретной моделью
    suspend fun onCarModelActions(cb: TgCallbackQuery, modelId: Long) {
        val userId = cb.from.id
        val model = ctx.carModelRepo.findById(modelId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Модель не найдена"); return
        }
        val chatsCount = ctx.chatRepo.findAll().count { it.carModelId == modelId }
        val ownersCount = ctx.ownerRepo.countByModel(modelId)
        val canEdit = ctx.isSuperAdmin(userId) || (chatsCount == 0 && ownersCount == 0L)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "🚗 <b>${model.name}</b>\nЧатов: $chatsCount | Владельцев: $ownersCount",
            markup = Keyboards.carModelActions(modelId, canEdit),
        )
    }

    // Callback: добавить новую модель (глобально, без привязки к чату)
    suspend fun onCarModelAdd(cb: TgCallbackQuery) {
        val userId = cb.from.id
        ctx.state.set(userId, BotStep.AwaitNewCarModelAdmin)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи название новой модели (например: <i>Haval H7</i>):",
        )
    }

    // Callback: переименовать модель
    suspend fun onCarModelRename(cb: TgCallbackQuery, modelId: Long) {
        val userId = cb.from.id
        val model = ctx.carModelRepo.findById(modelId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Модель не найдена"); return
        }
        val chatsCount = ctx.chatRepo.findAll().count { it.carModelId == modelId }
        val ownersCount = ctx.ownerRepo.countByModel(modelId)
        if (!ctx.isSuperAdmin(userId) && (chatsCount > 0 || ownersCount > 0)) {
            ctx.tg.answerCallbackQuery(cb.id, "🔒 Модель используется — только суперадмин", showAlert = true)
            return
        }
        ctx.state.set(userId, BotStep.AwaitRenameCarModel(modelId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи новое название для <b>${model.name}</b>:",
        )
    }

    // Callback: удалить модель
    suspend fun onCarModelDel(cb: TgCallbackQuery, modelId: Long) {
        val model = ctx.carModelRepo.findById(modelId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Модель не найдена"); return
        }
        val chatsCount = ctx.chatRepo.findAll().count { it.carModelId == modelId }
        val ownersCount = ctx.ownerRepo.countByModel(modelId)
        if (!ctx.isSuperAdmin(cb.from.id) && (chatsCount > 0 || ownersCount > 0)) {
            ctx.tg.answerCallbackQuery(
                cb.id,
                "🔒 Нельзя удалить: модель используется ($chatsCount чатов, $ownersCount владельцев)",
                showAlert = true,
            )
            return
        }
        logger.info { "<f3a9e201> Car model deleted id=$modelId name=${model.name} by user=${cb.from.id} chats=$chatsCount owners=$ownersCount" }
        ctx.carModelRepo.delete(modelId)
        ctx.tg.answerCallbackQuery(cb.id, "Удалено ✓")
        onCarModelsMenu(cb)
    }

    // Текстовый ввод: название новой модели (из admin-панели, без привязки к чату)
    suspend fun handleNewCarModelAdminText(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        val name = msg.text?.trim() ?: return
        val existing = ctx.carModelRepo.findByName(name)
        if (existing != null) {
            ctx.tg.sendMessage(chatId = userId, text = "⚠️ Модель <b>$name</b> уже существует.")
            return
        }
        val modelId = ctx.carModelRepo.insert(name)
        logger.info { "<c7d4b891> Car model created id=$modelId name=$name by user=$userId" }
        ctx.tg.sendMessage(chatId = userId, text = "✅ Модель <b>$name</b> добавлена.")
    }

    // Текстовый ввод: новое название для переименования модели
    suspend fun handleRenameCarModelText(msg: TgMessage, modelId: Long) {
        val userId = msg.from?.id ?: return
        val name = msg.text?.trim() ?: return
        val existing = ctx.carModelRepo.findByName(name)
        if (existing != null && existing.id != modelId) {
            ctx.tg.sendMessage(chatId = userId, text = "⚠️ Модель с названием <b>$name</b> уже существует.")
            return
        }
        ctx.carModelRepo.rename(modelId, name)
        logger.info { "<a1b2c3d4> Car model renamed id=$modelId new_name=$name by user=$userId" }
        ctx.tg.sendMessage(chatId = userId, text = "✅ Модель переименована в <b>$name</b>.")
    }

    // ───────── Города (только суперадмин) ─────────

    // Callback: список городов
    suspend fun onCitiesMenu(cb: TgCallbackQuery) {
        val userId = cb.from.id
        if (!ctx.isSuperAdmin(userId)) {
            ctx.tg.answerCallbackQuery(cb.id, "⛔ Только суперадмин", showAlert = true); return
        }
        val cities = ctx.cityRepo.findAll()
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "🏙 Города (${cities.size}):",
            markup = Keyboards.adminCityList(cities),
        )
    }

    // Callback: действия с конкретным городом
    suspend fun onCityActions(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        if (!ctx.isSuperAdmin(userId)) {
            ctx.tg.answerCallbackQuery(cb.id, "⛔ Только суперадмин", showAlert = true); return
        }
        val city = ctx.cityRepo.findById(cityId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Город не найден"); return
        }
        val ownersCount = ctx.ownerRepo.countByCity(cityId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "🏙 <b>${city.name}</b>\nВладельцев из этого города: $ownersCount",
            markup = Keyboards.adminCityActions(cityId),
        )
    }

    // Callback: переименовать город
    suspend fun onCityRename(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        if (!ctx.isSuperAdmin(userId)) {
            ctx.tg.answerCallbackQuery(cb.id, "⛔ Только суперадмин", showAlert = true); return
        }
        val city = ctx.cityRepo.findById(cityId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Город не найден"); return
        }
        ctx.state.set(userId, BotStep.AwaitRenameCity(cityId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи новое название для города <b>${city.name}</b>:",
        )
    }

    // Callback: удалить город (каскад в БД убивает чекины)
    suspend fun onCityDel(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        if (!ctx.isSuperAdmin(userId)) {
            ctx.tg.answerCallbackQuery(cb.id, "⛔ Только суперадмин", showAlert = true); return
        }
        val city = ctx.cityRepo.findById(cityId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, "Город не найден"); return
        }
        val ownersCount = ctx.ownerRepo.countByCity(cityId)
        logger.info { "<e9f7c042> City deleted id=$cityId name=${city.name} by user=$userId owners=$ownersCount" }
        ctx.cityRepo.delete(cityId)
        ctx.tg.answerCallbackQuery(cb.id, "Удалено ✓ (чекины: $ownersCount)")
        onCitiesMenu(cb)
    }

    // Текстовый ввод: новое название города
    suspend fun handleCityRenameText(msg: TgMessage, cityId: Long) {
        val userId = msg.from?.id ?: return
        val name = msg.text?.trim() ?: return
        val existing = ctx.cityRepo.findByName(name)
        if (existing != null && existing.id != cityId) {
            ctx.tg.sendMessage(chatId = userId, text = "⚠️ Город <b>$name</b> уже существует.")
            return
        }
        ctx.cityRepo.rename(cityId, name)
        logger.info { "<d2e8f193> City renamed id=$cityId new_name=$name by user=$userId" }
        ctx.tg.sendMessage(chatId = userId, text = "✅ Город переименован в <b>$name</b>.")
    }
}
