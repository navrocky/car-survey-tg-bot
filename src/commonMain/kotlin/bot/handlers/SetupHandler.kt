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
import kotlin.time.Duration.Companion.milliseconds


class SetupHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("SetupHandler")

    private data class PendingSetup(val chatId: Long, val cmdMsgId: Int, val botMsgId: Int)

    private val pendingSetupMsg = mutableMapOf<Long, PendingSetup>()

    // /setup в группе → отправляем кнопку со ссылкой в личку
    suspend fun handleSetup(msg: TgMessage) {
        val chatId = msg.chat.id
        val userId = msg.from?.id ?: return
        // Язык группы определён при setup; для самого сообщения в группе используем хранённый или fallback
        val chat = ctx.chatRepo.findById(chatId)
        val s = ctx.stringsFor(chat?.lang ?: msg.from.languageCode)
        logger.info { "<7f0d5b63> Setup initiated chat=$chatId user=$userId" }
        val url = "https://t.me/${ctx.config.botUsername}?start=setup_$chatId"
        val sent = ctx.tg.sendMessage(
            chatId = chatId,
            text = s.setupOpenPrivatePrompt,
            markup = InlineKeyboard(listOf(listOf(InlineButton(text = s.setupOpenPrivateBtn, url = url)))),
        )
        pendingSetupMsg[userId] = PendingSetup(chatId, msg.messageId, sent.messageId)
        ctx.scope.launch {
            delay((ctx.config.msgDeleteDelaySec * 1000).milliseconds)
            pendingSetupMsg.remove(userId)?.let { deleteSetupMessages(it) }
        }
    }

    // /start setup_<chatId> в личке — язык берём у администратора
    suspend fun handleSetupStart(msg: TgMessage, targetChatId: Long) {
        val userId = msg.from?.id ?: return
        val adminLang = msg.from.languageCode
        val s = ctx.stringsFor(adminLang)
        pendingSetupMsg.remove(userId)?.let { deleteSetupMessages(it) }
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
            markup = Keyboards.modelList(models, targetChatId, s),
        )
    }

    private suspend fun deleteSetupMessages(p: PendingSetup) {
        runCatching { ctx.tg.deleteMessage(p.chatId, p.cmdMsgId) }
            .onFailure { logger.debug { "<3a1b9e72> Cannot delete /setup cmd msg=${p.cmdMsgId} chat=${p.chatId} (no permission)" } }
        runCatching { ctx.tg.deleteMessage(p.chatId, p.botMsgId) }
            .onFailure { logger.warn(throwable = it) { "<5c2d8f41> Failed to delete setup prompt msg=${p.botMsgId} chat=${p.chatId}" } }
    }

    // Callback: выбрана существующая модель — сохраняем с языком администратора
    suspend fun onModelSelected(cb: TgCallbackQuery, modelId: Long, targetChatId: Long) {
        val userId = cb.from.id
        val adminLang = cb.from.languageCode ?: "en"
        val s = ctx.stringsFor(adminLang)
        val model = ctx.carModelRepo.findById(modelId) ?: return
        val existingChat = ctx.chatRepo.findById(targetChatId)
        val title = existingChat?.title?.takeIf { it.isNotBlank() }
            ?: runCatching { ctx.tg.getChat(targetChatId).title }.getOrNull()
        logger.info { "<2b8e4c91> Chat=$targetChatId linked to model=${model.name} by user=$userId lang=$adminLang title=$title" }
        ctx.chatRepo.upsert(targetChatId, title, modelId, lang = adminLang)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.setupLinkedPrivate(model.name),
        )
        ctx.tg.sendMessage(chatId = targetChatId, text = ctx.stringsFor(adminLang).setupLinkedGroup(model.name))
    }

    // Callback: добавить новую модель
    suspend fun onNewModel(cb: TgCallbackQuery, targetChatId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.state.set(userId, BotStep.AwaitNewCarModel(targetChatId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.setupTypeModelName,
        )
    }

    // Текстовый ввод названия новой модели
    suspend fun handleNewCarModelText(msg: TgMessage, targetChatId: Long) {
        val userId = msg.from?.id ?: return
        val adminLang = msg.from.languageCode ?: "en"
        val s = ctx.stringsFor(adminLang)
        val name = msg.text?.trim() ?: return
        ctx.state.clear(userId)

        val existing = ctx.carModelRepo.findByName(name)
        val modelId = existing?.id ?: ctx.carModelRepo.insert(name)
        logger.info { "<a3d1f706> New car model '$name' (id=$modelId) linked to chat=$targetChatId by user=$userId lang=$adminLang" }
        val chat = ctx.chatRepo.findById(targetChatId)
        val title = chat?.title?.takeIf { it.isNotBlank() }
            ?: runCatching { ctx.tg.getChat(targetChatId).title }.getOrNull()
        ctx.chatRepo.upsert(targetChatId, title, modelId, lang = adminLang)

        ctx.tg.sendMessage(chatId = userId, text = s.setupModelAdded(name))
        ctx.tg.sendMessage(chatId = targetChatId, text = ctx.stringsFor(adminLang).setupLinkedGroup(name))
    }

    // Бот добавлен в группу
    suspend fun handleBotAdded(msg: TgMessage) {
        // Для нового чата язык ещё не задан, используем язык добавившего участника или English
        val s = ctx.stringsFor(msg.from?.languageCode)
        ctx.tg.sendMessage(chatId = msg.chat.id, text = s.botAddedWelcome)
    }
}
