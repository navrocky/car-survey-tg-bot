package bot.handlers

import bot.BotContext
import bot.BotStep
import bot.Keyboards
import dev.shivathapaa.logger.api.LoggerFactory
import repo.Modification
import telegram.InlineKeyboard
import telegram.InlineButton
import telegram.TgCallbackQuery
import telegram.TgMessage
import util.normalizeName

class AdminHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("AdminHandler")

    suspend fun handleAdmin(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        val s = ctx.stringsFor(msg.from.languageCode)
        logger.debug { "<51f8a3c6> Admin panel requested user=$userId" }
        if (!ctx.isAnyChatAdmin(userId)) {
            logger.info { "<c9d27e04> Admin panel rejected: not admin user=$userId" }
            ctx.tg.sendMessage(chatId = userId, text = s.adminsOnly)
            ctx.commands.hideAdminMenu(userId)
            return
        }
        ctx.tg.sendMessage(
            chatId = userId,
            text = s.adminPanel,
            markup = Keyboards.adminTopMenu(ctx.isSuperAdmin(userId), s),
        )
        ctx.commands.showAdminMenu(userId)
    }

    suspend fun onAdminTop(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.adminPanel,
            markup = Keyboards.adminTopMenu(ctx.isSuperAdmin(userId), s),
        )
    }

    suspend fun onMyGroups(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val adminChats = ctx.adminChatsOf(userId)
        ctx.tg.answerCallbackQuery(cb.id)
        if (adminChats.isEmpty()) {
            ctx.tg.editMessageText(
                chatId = userId,
                messageId = cb.message!!.messageId,
                text = s.noAdminChats,
                markup = Keyboards.adminTopMenu(ctx.isSuperAdmin(userId), s),
            )
            return
        }
        val pairs = adminChats.map { chat ->
            val model = ctx.carModelRepo.findById(chat.carModelId)
            val displayTitle = chat.title?.takeIf { it.isNotBlank() }
                ?: runCatching { ctx.tg.getChat(chat.id).title }.getOrNull()
                ?: "${chat.id}"
            chat.id to "$displayTitle (${model?.name ?: "?"})"
        }
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.chooseGroup,
            markup = Keyboards.chatList(pairs, s),
        )
    }

    suspend fun onChatSelected(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val chat = ctx.chatRepo.findById(chatId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.chatNotFound); return
        }
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val activeRollCall = ctx.rollCallRepo.findActive(chatId)
        ctx.tg.answerCallbackQuery(cb.id)
        val displayTitle = chat.title?.takeIf { it.isNotBlank() } ?: ctx.chatDisplayTitle(chatId)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.chatInfo(displayTitle, model?.name ?: "?", activeRollCall != null),
            markup = Keyboards.adminChatMenu(chatId, s),
        )
    }

    // ── Язык группы ──────────────────────────────────────────────────────────

    suspend fun onChatLang(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val chat = ctx.chatRepo.findById(chatId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.chatNotFound); return
        }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.langCurrent(chat.lang),
            markup = Keyboards.langMenu(chatId, s),
        )
    }

    suspend fun onChatLangSet(cb: TgCallbackQuery, lang: String, chatId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.chatRepo.updateLang(chatId, lang)
        logger.info { "<b4c1d092> Chat lang changed chatId=$chatId lang=$lang by user=$userId" }
        ctx.tg.answerCallbackQuery(cb.id, s.langChanged(lang))
        // Вернуться в меню чата на обновлённом языке группы
        val chat = ctx.chatRepo.findById(chatId) ?: return
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val activeRollCall = ctx.rollCallRepo.findActive(chatId)
        val displayTitle = chat.title?.takeIf { it.isNotBlank() } ?: ctx.chatDisplayTitle(chatId)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.chatInfo(displayTitle, model?.name ?: "?", activeRollCall != null),
            markup = Keyboards.adminChatMenu(chatId, s),
        )
    }

    // ── Перекличка ───────────────────────────────────────────────────────────

    suspend fun onRollCall(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val existing = ctx.rollCallRepo.findActive(chatId)
        if (existing != null) {
            ctx.tg.answerCallbackQuery(cb.id, s.rollCallAlreadyActive, showAlert = true)
            ctx.tg.editMessageText(
                chatId = userId,
                messageId = cb.message!!.messageId,
                text = s.confirmRestartRollCall,
                markup = InlineKeyboard(listOf(listOf(
                    InlineButton(s.btnRestartRollCall, callbackData = "rollcall_restart:$chatId"),
                    InlineButton(s.btnCancel, callbackData = "admin_chat:$chatId"),
                ))),
            )
            return
        }
        ctx.tg.answerCallbackQuery(cb.id)
        startRollCall(cb, chatId)
    }

    suspend fun onRollCallRestart(cb: TgCallbackQuery, chatId: Long) {
        val existing = ctx.rollCallRepo.findActive(chatId)
        if (existing != null) {
            val chat = ctx.chatRepo.findById(chatId)
            val sGroup = ctx.stringsFor(chat?.lang)
            existing.messageId?.let { msgId ->
                runCatching { ctx.tg.editMessageText(chatId, msgId, sGroup.rollCallEndedShort) }
                runCatching { ctx.tg.unpinChatMessage(chatId, msgId) }
            }
            ctx.rollCallRepo.close(existing.id)
        }
        ctx.tg.answerCallbackQuery(cb.id)
        startRollCall(cb, chatId)
    }

    private suspend fun startRollCall(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val chat = ctx.chatRepo.findById(chatId) ?: return
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val sGroup = ctx.stringsFor(chat.lang)
        logger.info { "<8e1b4d92> Roll call started chat=$chatId model=${model?.name}" }
        val rollCallId = ctx.rollCallRepo.create(chatId)

        // Перекличка — в тему, где выполнен /setup. Если тему удалили — в General.
        val rollCallText = sGroup.rollCallMessage(model?.name ?: "")
        val rollCallMsg = runCatching { ctx.tg.sendMessage(chatId = chatId, text = rollCallText, threadId = chat.threadId) }
            .getOrElse { e ->
                if (chat.threadId == null) throw e
                logger.warn(throwable = e) { "<d16b9f30> Roll call: cannot post to thread=${chat.threadId} chat=$chatId, falling back to General" }
                ctx.tg.sendMessage(chatId = chatId, text = rollCallText)
            }
        ctx.rollCallRepo.setMessageId(rollCallId, rollCallMsg.messageId)
        val pinned = runCatching { ctx.tg.pinChatMessage(chatId, rollCallMsg.messageId) }
            .onFailure { logger.warn { "<e63b0f95> Cannot pin roll call msg=${rollCallMsg.messageId} chat=$chatId: ${it.message}" } }
            .isSuccess

        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.rollCallStarted(pinned),
            markup = Keyboards.adminChatMenu(chatId, s),
        )
    }

    suspend fun onEndRollCall(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val existing = ctx.rollCallRepo.findActive(chatId)
        if (existing == null) {
            ctx.tg.answerCallbackQuery(cb.id, s.noActiveRollCall, showAlert = true)
            return
        }
        val chat = ctx.chatRepo.findById(chatId)
        val sGroup = ctx.stringsFor(chat?.lang)
        existing.messageId?.let { msgId ->
            val count = ctx.rollCallRepo.countParticipants(existing.id)
            logger.info { "<0a6f3c57> Roll call ended chat=$chatId total=$count participants" }
            runCatching { ctx.tg.editMessageText(chatId, msgId, sGroup.rollCallEndedWithCount(count)) }
            runCatching { ctx.tg.unpinChatMessage(chatId, msgId) }
        }
        ctx.rollCallRepo.close(existing.id)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.rollCallEndedPrivate,
            markup = Keyboards.adminChatMenu(chatId, s),
        )
    }

    // ── Комплектации ─────────────────────────────────────────────────────────

    suspend fun onModsMenu(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val chat = ctx.chatRepo.findById(chatId) ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val mods = ctx.modRepo.findByModel(chat.carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.modsHeader(model?.name ?: "?"),
            markup = Keyboards.modsMenu(mods, chatId, s),
        )
    }

    // Комплектация, только если она относится к модели этой группы (права проверены именно на неё)
    private suspend fun modOfChat(chatId: Long, modId: Long): Modification? {
        val chat = ctx.chatRepo.findById(chatId) ?: return null
        return ctx.modRepo.findById(modId)?.takeIf { it.carModelId == chat.carModelId }
    }

    suspend fun onModAction(cb: TgCallbackQuery, chatId: Long, modId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val mod = modOfChat(chatId, modId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.modNotFound); return
        }
        val ownersCount = ctx.ownerRepo.countByModification(modId)
        val canEdit = ctx.isSuperAdmin(userId) || ownersCount == 0L
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.modInfo(mod.name, ownersCount),
            markup = Keyboards.modActions(chatId, modId, canEdit, s),
        )
    }

    suspend fun onModAdd(cb: TgCallbackQuery, chatId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val chat = ctx.chatRepo.findById(chatId) ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        ctx.state.set(userId, BotStep.AwaitNewModName(chat.carModelId, chatId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.typeNewModName,
        )
    }

    suspend fun onModRename(cb: TgCallbackQuery, chatId: Long, modId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val mod = modOfChat(chatId, modId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.modNotFound); return
        }
        val ownersCount = ctx.ownerRepo.countByModification(modId)
        if (!ctx.isSuperAdmin(userId) && ownersCount > 0) {
            ctx.tg.answerCallbackQuery(cb.id, s.modLockedSuperadmin, showAlert = true)
            return
        }
        val chat = ctx.chatRepo.findById(chatId) ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        ctx.state.set(userId, BotStep.AwaitRenameModification(modId, chat.carModelId, chatId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.typeRenameModName(mod.name),
        )
    }

    suspend fun onModDel(cb: TgCallbackQuery, chatId: Long, modId: Long) {
        val s = ctx.stringsFor(cb.from.languageCode)
        val mod = modOfChat(chatId, modId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.modNotFound); return
        }
        val ownersCount = ctx.ownerRepo.countByModification(modId)
        if (!ctx.isSuperAdmin(cb.from.id) && ownersCount > 0) {
            ctx.tg.answerCallbackQuery(cb.id, s.modDeletedSuperadminOnly, showAlert = true)
            return
        }
        logger.info { "<4e9c1a30> Modification deleted by user=${cb.from.id} modId=$modId name=${mod.name} chat=$chatId owners=$ownersCount" }
        ctx.modRepo.delete(modId)
        ctx.tg.answerCallbackQuery(cb.id, s.deleted)
        onModsMenu(cb, chatId)
    }

    suspend fun handleModRenameText(msg: TgMessage, modId: Long) {
        val userId = msg.from?.id ?: return
        val s = ctx.stringsFor(msg.from.languageCode)
        val name = normalizeName(msg.text) ?: return
        val carModelId = ctx.modRepo.findById(modId)?.carModelId ?: return
        val duplicate = ctx.modRepo.findByName(carModelId, name)
        if (duplicate != null && duplicate.id != modId) {
            ctx.tg.sendMessage(chatId = userId, text = s.modAlreadyExists(duplicate.name))
            return
        }
        logger.info { "<b3d8f012> Modification renamed id=$modId new_name=$name by user=$userId" }
        ctx.modRepo.rename(modId, name)
        ctx.tg.sendMessage(chatId = userId, text = s.modRenamed(name))
    }

    suspend fun handleNewModNameText(msg: TgMessage, carModelId: Long) {
        val userId = msg.from?.id ?: return
        val s = ctx.stringsFor(msg.from.languageCode)
        val name = normalizeName(msg.text) ?: return
        val existing = ctx.modRepo.findByName(carModelId, name)
        if (existing != null) {
            ctx.tg.sendMessage(chatId = userId, text = s.modAlreadyExists(existing.name))
            return
        }
        logger.info { "<d7b2e894> New modification added by user=$userId model=$carModelId name=$name" }
        ctx.modRepo.insert(carModelId, name)
        val model = ctx.carModelRepo.findById(carModelId)
        ctx.tg.sendMessage(chatId = userId, text = s.modAdded(name, model?.name ?: "?"))
    }

    // ── Модели авто ──────────────────────────────────────────────────────────

    suspend fun onCarModelsMenu(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val models = ctx.carModelRepo.findAll()
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.modelsHeader(models.size),
            markup = Keyboards.carModelList(models, s),
        )
    }

    suspend fun onCarModelActions(cb: TgCallbackQuery, modelId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val model = ctx.carModelRepo.findById(modelId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.modelNotFound); return
        }
        val chatsCount = ctx.chatRepo.findAll().count { it.carModelId == modelId }
        val ownersCount = ctx.ownerRepo.countByModel(modelId)
        val canEdit = ctx.isSuperAdmin(userId) || (chatsCount == 0 && ownersCount == 0L)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.modelInfo(model.name, chatsCount, ownersCount),
            markup = Keyboards.carModelActions(modelId, canEdit, s),
        )
    }

    suspend fun onCarModelAdd(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.state.set(userId, BotStep.AwaitNewCarModelAdmin)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.typeNewModelName,
        )
    }

    suspend fun onCarModelRename(cb: TgCallbackQuery, modelId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val model = ctx.carModelRepo.findById(modelId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.modelNotFound); return
        }
        val chatsCount = ctx.chatRepo.findAll().count { it.carModelId == modelId }
        val ownersCount = ctx.ownerRepo.countByModel(modelId)
        if (!ctx.isSuperAdmin(userId) && (chatsCount > 0 || ownersCount > 0)) {
            ctx.tg.answerCallbackQuery(cb.id, s.modelLockedSuperadmin, showAlert = true)
            return
        }
        ctx.state.set(userId, BotStep.AwaitRenameCarModel(modelId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.typeRenameModelName(model.name),
        )
    }

    suspend fun onCarModelDel(cb: TgCallbackQuery, modelId: Long) {
        val s = ctx.stringsFor(cb.from.languageCode)
        val model = ctx.carModelRepo.findById(modelId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.modelNotFound); return
        }
        val chatsCount = ctx.chatRepo.findAll().count { it.carModelId == modelId }
        val ownersCount = ctx.ownerRepo.countByModel(modelId)
        if (!ctx.isSuperAdmin(cb.from.id) && (chatsCount > 0 || ownersCount > 0)) {
            ctx.tg.answerCallbackQuery(cb.id, s.modelInUseCannotDelete(chatsCount, ownersCount), showAlert = true)
            return
        }
        logger.info { "<f3a9e201> Car model deleted id=$modelId name=${model.name} by user=${cb.from.id}" }
        ctx.carModelRepo.delete(modelId)
        ctx.tg.answerCallbackQuery(cb.id, s.deleted)
        onCarModelsMenu(cb)
    }

    suspend fun handleNewCarModelAdminText(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        val s = ctx.stringsFor(msg.from.languageCode)
        val name = msg.text?.trim() ?: return
        val existing = ctx.carModelRepo.findByName(name)
        if (existing != null) {
            ctx.tg.sendMessage(chatId = userId, text = s.modelAlreadyExists(name))
            return
        }
        val modelId = ctx.carModelRepo.insert(name)
        logger.info { "<c7d4b891> Car model created id=$modelId name=$name by user=$userId" }
        ctx.tg.sendMessage(chatId = userId, text = s.modelAdded(name))
    }

    suspend fun handleRenameCarModelText(msg: TgMessage, modelId: Long) {
        val userId = msg.from?.id ?: return
        val s = ctx.stringsFor(msg.from.languageCode)
        val name = msg.text?.trim() ?: return
        val existing = ctx.carModelRepo.findByName(name)
        if (existing != null && existing.id != modelId) {
            ctx.tg.sendMessage(chatId = userId, text = s.modelAlreadyExists(name))
            return
        }
        ctx.carModelRepo.rename(modelId, name)
        logger.info { "<a1b2c3d4> Car model renamed id=$modelId new_name=$name by user=$userId" }
        ctx.tg.sendMessage(chatId = userId, text = s.modelRenamed(name))
    }

    // ── Города (суперадмин) ──────────────────────────────────────────────────

    suspend fun onCitiesMenu(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        if (!ctx.isSuperAdmin(userId)) {
            ctx.tg.answerCallbackQuery(cb.id, s.superadminOnly, showAlert = true); return
        }
        val cities = ctx.cityRepo.findAll()
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.citiesHeader(cities.size),
            markup = Keyboards.adminCityList(cities, s),
        )
    }

    suspend fun onCityActions(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        if (!ctx.isSuperAdmin(userId)) {
            ctx.tg.answerCallbackQuery(cb.id, s.superadminOnly, showAlert = true); return
        }
        val city = ctx.cityRepo.findById(cityId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.cityNotFound); return
        }
        val ownersCount = ctx.ownerRepo.countByCity(cityId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.cityInfo(city.name, ownersCount),
            markup = Keyboards.adminCityActions(cityId, s),
        )
    }

    suspend fun onCityRename(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        if (!ctx.isSuperAdmin(userId)) {
            ctx.tg.answerCallbackQuery(cb.id, s.superadminOnly, showAlert = true); return
        }
        val city = ctx.cityRepo.findById(cityId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.cityNotFound); return
        }
        ctx.state.set(userId, BotStep.AwaitRenameCity(cityId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.typeRenameCityName(city.name),
        )
    }

    suspend fun onCityDel(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        if (!ctx.isSuperAdmin(userId)) {
            ctx.tg.answerCallbackQuery(cb.id, s.superadminOnly, showAlert = true); return
        }
        val city = ctx.cityRepo.findById(cityId) ?: run {
            ctx.tg.answerCallbackQuery(cb.id, s.cityNotFound); return
        }
        val ownersCount = ctx.ownerRepo.countByCity(cityId)
        logger.info { "<e9f7c042> City deleted id=$cityId name=${city.name} by user=$userId owners=$ownersCount" }
        ctx.cityRepo.delete(cityId)
        ctx.tg.answerCallbackQuery(cb.id, s.cityDeleted(ownersCount))
        onCitiesMenu(cb)
    }

    suspend fun handleCityRenameText(msg: TgMessage, cityId: Long) {
        val userId = msg.from?.id ?: return
        val s = ctx.stringsFor(msg.from.languageCode)
        val name = normalizeName(msg.text) ?: return
        val existing = ctx.cityRepo.findByName(name)
        if (existing != null && existing.id != cityId) {
            ctx.tg.sendMessage(chatId = userId, text = s.cityAlreadyExists(name))
            return
        }
        ctx.cityRepo.rename(cityId, name)
        logger.info { "<d2e8f193> City renamed id=$cityId new_name=$name by user=$userId" }
        ctx.tg.sendMessage(chatId = userId, text = s.cityRenamed(name))
    }
}
