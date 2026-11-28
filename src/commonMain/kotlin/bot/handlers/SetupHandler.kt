package bot.handlers

import bot.BotContext
import bot.BotStep
import bot.Keyboards
import dev.shivathapaa.logger.api.LoggerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import telegram.InlineButton
import telegram.InlineKeyboard
import telegram.TgCallbackQuery
import telegram.TgMessage
import telegram.isFromAnonymousAdmin
import telegram.topicId
import kotlin.time.Duration.Companion.milliseconds


class SetupHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("SetupHandler")

    private data class PendingSetup(val chatId: Long, val cmdMsgId: Int, val botMsgId: Int)

    // Ключ — (userId, chatId)
    private val pendingSetupMsg = mutableMapOf<Pair<Long, Long>, PendingSetup>()

    // /setup в группе → отправляем кнопку со ссылкой в личку (в ту же тему, где написана команда)
    suspend fun handleSetup(msg: TgMessage) {
        val chatId = msg.chat.id
        val userId = msg.from?.id ?: return
        val threadId = msg.topicId()
        // Язык группы определён при setup; для самого сообщения в группе используем хранённый или fallback
        val chat = ctx.chatRepo.findById(chatId)
        val s = ctx.stringsFor(chat?.lang ?: msg.from.languageCode)

        // Анонимного админа проверить нельзя (from = GroupAnonymousBot), но писать от имени группы
        // может только админ. Реальная проверка всё равно повторяется в личке по тому, кто нажал кнопку.
        if (!msg.isFromAnonymousAdmin() && !ctx.isChatAdmin(chatId, userId)) {
            logger.info { "<e7c41a09> Setup rejected: not admin chat=$chatId user=$userId" }
            if (ctx.replyEphemeral(msg, s.setupAdminsOnly)) return
            val sent = ctx.tg.sendMessage(chatId = chatId, text = s.setupAdminsOnly, threadId = threadId)
            ctx.scope.launch {
                delay((ctx.config.msgDeleteDelaySec * 1000).milliseconds)
                deleteSetupMessages(PendingSetup(chatId, msg.messageId, sent.messageId))
            }
            return
        }

        logger.info { "<7f0d5b63> Setup initiated chat=$chatId thread=$threadId user=$userId" }
        val payload = "setup_$chatId" + (threadId?.let { "_$it" } ?: "")
        val url = "https://t.me/${ctx.config.botUsername}?start=$payload"
        val markup = InlineKeyboard(listOf(listOf(InlineButton(text = s.setupOpenPrivateBtn, url = url))))
        // Эфемерное приглашение никому не мешает — удалять его по таймеру не нужно
        if (ctx.replyEphemeral(msg, s.setupOpenPrivatePrompt, markup)) return
        val sent = ctx.tg.sendMessage(
            chatId = chatId,
            text = s.setupOpenPrivatePrompt,
            markup = markup,
            threadId = threadId,
        )
        val key = userId to chatId
        pendingSetupMsg.remove(key)?.let { deleteSetupMessages(it) }
        val pending = PendingSetup(chatId, msg.messageId, sent.messageId)
        pendingSetupMsg[key] = pending
        ctx.scope.launch {
            delay((ctx.config.msgDeleteDelaySec * 1000).milliseconds)
            if (pendingSetupMsg[key] === pending) {
                pendingSetupMsg.remove(key)
                deleteSetupMessages(pending)
            }
        }
    }

    // /start setup_<chatId>[_<threadId>] в личке — язык берём у администратора
    suspend fun handleSetupStart(msg: TgMessage, targetChatId: Long, threadId: Int?) {
        val userId = msg.from?.id ?: return
        val adminLang = msg.from.languageCode
        val s = ctx.stringsFor(adminLang)
        pendingSetupMsg.remove(userId to targetChatId)?.let { deleteSetupMessages(it) }
        // Ссылку setup_<chatId> может собрать кто угодно — проверяем права того, кто её открыл
        if (!ctx.isChatAdmin(targetChatId, userId)) {
            logger.info { "<9b3f6d28> Setup deep-link rejected: not admin chat=$targetChatId user=$userId" }
            ctx.tg.sendMessage(chatId = userId, text = s.setupAdminsOnly)
            return
        }
        val chat = ctx.chatRepo.findById(targetChatId)
        val models = ctx.carModelRepo.findAll()

        val text = if (chat != null) {
            val modelName = ctx.carModelRepo.findById(chat.carModelId)?.name ?: "?"
            s.setupCurrentModel(modelName)
        } else {
            val chatTitle = ctx.chatDisplayTitle(targetChatId)
            s.setupSelectModel(chatTitle)
        }
        ctx.tg.sendMessage(
            chatId = userId,
            text = text,
            markup = Keyboards.modelList(models, targetChatId, threadId, s),
        )
    }

    private suspend fun deleteSetupMessages(p: PendingSetup) {
        // У эфемерной команды id 0 — в чате её никто, кроме автора, не видит
        if (p.cmdMsgId != 0) {
            runCatching { ctx.tg.deleteMessage(p.chatId, p.cmdMsgId) }
                .onFailure { logger.debug { "<3a1b9e72> Cannot delete /setup cmd msg=${p.cmdMsgId} chat=${p.chatId} (no permission)" } }
        }
        runCatching { ctx.tg.deleteMessage(p.chatId, p.botMsgId) }
            .onFailure { logger.warn(throwable = it) { "<5c2d8f41> Failed to delete setup prompt msg=${p.botMsgId} chat=${p.chatId}" } }
    }

    // Права могли отобрать между открытием ссылки и нажатием кнопки — проверяем ещё раз
    private suspend fun rejectIfNotAdmin(cb: TgCallbackQuery, targetChatId: Long): Boolean {
        if (ctx.isChatAdmin(targetChatId, cb.from.id)) return false
        logger.info { "<4a8e1c75> Setup callback rejected: not admin chat=$targetChatId user=${cb.from.id}" }
        ctx.tg.answerCallbackQuery(cb.id, ctx.stringsFor(cb.from.languageCode).setupAdminsOnly, showAlert = true)
        return true
    }

    // Callback: выбрана существующая модель — сохраняем с языком администратора
    suspend fun onModelSelected(cb: TgCallbackQuery, modelId: Long, targetChatId: Long, threadId: Int?) {
        val userId = cb.from.id
        if (rejectIfNotAdmin(cb, targetChatId)) return
        val adminLang = cb.from.languageCode ?: "en"
        val s = ctx.stringsFor(adminLang)
        val model = ctx.carModelRepo.findById(modelId) ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        val existingChat = ctx.chatRepo.findById(targetChatId)
        val title = existingChat?.title?.takeIf { it.isNotBlank() }
            ?: runCatching { ctx.tg.getChat(targetChatId).title }.getOrNull()
        logger.info { "<2b8e4c91> Chat=$targetChatId thread=$threadId linked to model=${model.name} by user=$userId lang=$adminLang title=$title" }
        ctx.chatRepo.upsert(targetChatId, title, modelId, lang = adminLang, threadId = threadId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.setupLinkedPrivate(model.name),
        )
        ctx.tg.sendMessage(chatId = targetChatId, text = s.setupLinkedGroup(model.name), threadId = threadId)
        ctx.commands.showAdminMenu(userId)
    }

    // Callback: добавить новую модель
    suspend fun onNewModel(cb: TgCallbackQuery, targetChatId: Long, threadId: Int?) {
        val userId = cb.from.id
        if (rejectIfNotAdmin(cb, targetChatId)) return
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.state.set(userId, BotStep.AwaitNewCarModel(targetChatId, threadId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.setupTypeModelName,
        )
    }

    // Текстовый ввод названия новой модели
    suspend fun handleNewCarModelText(msg: TgMessage, targetChatId: Long, threadId: Int?) {
        val userId = msg.from?.id ?: return
        val adminLang = msg.from.languageCode ?: "en"
        val s = ctx.stringsFor(adminLang)
        val name = msg.text?.trim() ?: return
        ctx.state.clear(userId)

        val existing = ctx.carModelRepo.findByName(name)
        val modelId = existing?.id ?: ctx.carModelRepo.insert(name)
        logger.info { "<a3d1f706> New car model '$name' (id=$modelId) linked to chat=$targetChatId thread=$threadId by user=$userId lang=$adminLang" }
        val chat = ctx.chatRepo.findById(targetChatId)
        val title = chat?.title?.takeIf { it.isNotBlank() }
            ?: runCatching { ctx.tg.getChat(targetChatId).title }.getOrNull()
        ctx.chatRepo.upsert(targetChatId, title, modelId, lang = adminLang, threadId = threadId)

        ctx.tg.sendMessage(chatId = userId, text = s.setupModelAdded(name))
        ctx.tg.sendMessage(chatId = targetChatId, text = s.setupLinkedGroup(name), threadId = threadId)
        ctx.commands.showAdminMenu(userId)
    }

    // Бот добавлен в группу
    suspend fun handleBotAdded(msg: TgMessage) {
        // Для нового чата язык ещё не задан, используем язык добавившего участника или English
        val s = ctx.stringsFor(msg.from?.languageCode)
        ctx.tg.sendMessage(chatId = msg.chat.id, text = s.botAddedWelcome, threadId = msg.topicId())
    }
}
