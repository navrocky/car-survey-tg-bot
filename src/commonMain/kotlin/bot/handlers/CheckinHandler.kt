package bot.handlers

import bot.BotContext
import dev.shivathapaa.logger.api.LoggerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import repo.Chat
import telegram.InlineButton
import telegram.InlineKeyboard
import telegram.TgMessage
import telegram.topicId


class CheckinHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("CheckinHandler")

    private data class PendingCheckin(val chatId: Long, val cmdMsgId: Int, val botMsgId: Int)

    // Ключ — (userId, chatId)
    private val pendingCheckinMsg = mutableMapOf<Pair<Long, Long>, PendingCheckin>()

    suspend fun handleCheckin(msg: TgMessage) {
        val chat = ctx.chatRepo.findById(msg.chat.id)
        if (chat == null) {
            logger.debug { "<f86a2d15> Checkin: chat=${msg.chat.id} not configured" }
            val s = ctx.stringsFor(null)
            if (ctx.replyEphemeral(msg, s.chatNotConfiguredGroup)) return
            ctx.tg.sendMessage(chatId = msg.chat.id, text = s.chatNotConfiguredGroup, threadId = msg.topicId())
            return
        }
        val s = ctx.stringsFor(chat.lang)
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val senderId = msg.from?.id ?: return
        val senderMention = msg.from.mention
        logger.info { "<c2b9e470> Checkin initiated chat=${msg.chat.id} user=$senderId model=${model?.name}" }

        // Последнее поле — тема, где написан /checkin (0 = General)
        val url = "https://t.me/${ctx.config.botUsername}?start=checkin_${msg.chat.id}_${senderId}_${msg.topicId() ?: 0}"

        val text = s.checkinPrompt(senderMention, model?.name ?: "")
        val markup = InlineKeyboard(listOf(listOf(InlineButton(text = s.btnRegister, url = url))))
        if (ctx.replyEphemeral(msg, text, markup)) return

        val reply = ctx.tg.sendMessage(
            chatId = msg.chat.id,
            text = text,
            markup = markup,
            disableNotification = true,
            threadId = msg.topicId(),
        )

        val pending = PendingCheckin(msg.chat.id, msg.messageId, reply.messageId)
        val key = senderId to msg.chat.id
        pendingCheckinMsg.remove(key)?.let { deleteCheckinMessages(it) }
        pendingCheckinMsg[key] = pending
        ctx.scope.launch {
            delay(ctx.config.msgDeleteDelaySec * 1000)
            if (pendingCheckinMsg[key] === pending) {
                pendingCheckinMsg.remove(key)
                deleteCheckinMessages(pending)
            }
        }
    }

    // Тема, откуда пользователь пришёл на регистрацию: (userId, chatId) → тема (null = General)
    private val sourceTopics = mutableMapOf<Pair<Long, Long>, Int?>()

    fun rememberTopic(userId: Long, chatId: Long, threadId: Int?) {
        sourceTopics[userId to chatId] = threadId
    }

    // Куда писать в группу о регистрации. Для старых ссылок и после рестарта — тема из /setup
    fun replyTopic(userId: Long, chat: Chat): Int? =
        if (sourceTopics.containsKey(userId to chat.id)) sourceTopics[userId to chat.id] else chat.threadId

    suspend fun deleteIfPending(senderId: Long, chatId: Long) {
        pendingCheckinMsg.remove(senderId to chatId)?.let { deleteCheckinMessages(it) }
    }

    private suspend fun deleteCheckinMessages(p: PendingCheckin) {
        // У эфемерной команды id 0 — удалять нечего
        if (p.cmdMsgId != 0) {
            runCatching { ctx.tg.deleteMessage(p.chatId, p.cmdMsgId) }
                .onFailure { logger.debug { "<b3e1a920> Cannot delete /checkin cmd msg=${p.cmdMsgId} chat=${p.chatId} (no permission)" } }
        }
        runCatching { ctx.tg.deleteMessage(p.chatId, p.botMsgId) }
            .onFailure { logger.warn(throwable = it) { "<d4f2c031> Failed to delete checkin reply msg=${p.botMsgId} chat=${p.chatId}" } }
    }
}
