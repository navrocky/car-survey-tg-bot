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

    // /admin в личке: показываем список настроенных чатов, где user is admin
    suspend fun handleAdmin(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        logger.debug { "<51f8a3c6> Admin panel requested user=$userId" }
        val allChats = ctx.chatRepo.findAll()
        val adminChats = allChats.filter { chat ->
            runCatching { ctx.tg.getChatMember(chat.id, userId).isAdmin }.getOrDefault(false)
        }
        if (adminChats.isEmpty()) {
            ctx.tg.sendMessage(
                chatId = userId,
                text = "⚠️ Ты не являешься администратором ни одного настроенного чата.\n" +
                    "Добавь бота в группу и выполни /setup.",
            )
            return
        }
        val pairs = adminChats.map { chat ->
            val model = ctx.carModelRepo.findById(chat.carModelId)
            chat.id to "${chat.title ?: "Чат ${chat.id}"} (${model?.name ?: "?"})"
        }
        ctx.tg.sendMessage(
            chatId = userId,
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

    // Callback: перезапуск переклички (закрыть старую, открыть новую)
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

    // Callback: меню управления комплектациями
    suspend fun onModsMenu(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val chat = ctx.chatRepo.findById(chatId) ?: return
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val mods = ctx.modRepo.findByModel(chat.carModelId)
        val listText = if (mods.isEmpty()) "(нет комплектаций)"
        else mods.joinToString("\n") { "• ${it.name}" }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "⚙️ Комплектации <b>${model?.name ?: "?"}</b>:\n$listText",
            markup = Keyboards.modsMenu(chatId),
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

    // Callback: показать список комплектаций для удаления
    suspend fun onModDelList(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val chat = ctx.chatRepo.findById(chatId) ?: return
        val mods = ctx.modRepo.findByModel(chat.carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "🗑 Выбери комплектацию для удаления:",
            markup = Keyboards.modDeleteList(mods, chatId),
        )
    }

    // Callback: удалить конкретную комплектацию
    suspend fun onModDel(cb: TgCallbackQuery, chatId: Long, modId: Long) {
        logger.info { "<4e9c1a30> Modification deleted by user=${cb.from.id} modId=$modId chat=$chatId" }
        ctx.modRepo.delete(modId)
        ctx.tg.answerCallbackQuery(cb.id, "Удалено ✓")
        onModsMenu(cb, chatId)
    }

    // Текстовый ввод названия новой комплектации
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
}
