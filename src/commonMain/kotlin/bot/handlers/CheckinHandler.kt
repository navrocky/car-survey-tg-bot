package bot.handlers

import bot.BotContext
import dev.shivathapaa.logger.api.LoggerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import telegram.InlineButton
import telegram.InlineKeyboard
import telegram.TgMessage


class CheckinHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("CheckinHandler")

    private data class PendingCheckin(val chatId: Long, val cmdMsgId: Int, val botMsgId: Int)

    private val pendingCheckinMsg = mutableMapOf<Long, PendingCheckin>()

    // /checkin в группе: бот отвечает кнопкой с deep-link и удаляет сообщения через 30 сек
    suspend fun handleCheckin(msg: TgMessage) {
        val chat = ctx.chatRepo.findById(msg.chat.id)
        if (chat == null) {
            logger.debug { "<f86a2d15> Checkin: chat=${msg.chat.id} not configured" }
            ctx.tg.sendMessage(
                chatId = msg.chat.id,
                text = "⚠️ Чат не настроен. Администратор должен выполнить /setup.",
            )
            return
        }
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val senderId = msg.from?.id ?: return
        val senderMention = msg.from.mention
        logger.info { "<c2b9e470> Checkin initiated chat=${msg.chat.id} user=$senderId model=${model?.name}" }

        val url = "https://t.me/${ctx.config.botUsername}?start=checkin_${msg.chat.id}_$senderId"

        val reply = ctx.tg.sendMessage(
            chatId = msg.chat.id,
            text = "$senderMention, зарегистрируй свой <b>${model?.name ?: "автомобиль"}</b>:",
            markup = InlineKeyboard(
                listOf(listOf(InlineButton(text = "🚗 Зарегистрироваться", url = url)))
            ),
            disableNotification = true,
        )

        val pending = PendingCheckin(msg.chat.id, msg.messageId, reply.messageId)
        pendingCheckinMsg[senderId] = pending
        ctx.scope.launch {
            delay(ctx.config.msgDeleteDelaySec * 1000)
            pendingCheckinMsg.remove(senderId)?.let { deleteCheckinMessages(it) }
        }
    }

    suspend fun deleteIfPending(senderId: Long) {
        pendingCheckinMsg.remove(senderId)?.let { deleteCheckinMessages(it) }
    }

    private suspend fun deleteCheckinMessages(p: PendingCheckin) {
        // Удаление команды пользователя требует прав — ошибка ожидаема, логируем как debug
        runCatching { ctx.tg.deleteMessage(p.chatId, p.cmdMsgId) }
            .onFailure { logger.debug { "<b3e1a920> Cannot delete /checkin cmd msg=${p.cmdMsgId} chat=${p.chatId} (no permission)" } }
        // Свои сообщения бот удаляет всегда без прав — ошибка здесь неожиданна
        runCatching { ctx.tg.deleteMessage(p.chatId, p.botMsgId) }
            .onFailure { logger.warn(throwable = it) { "<d4f2c031> Failed to delete checkin reply msg=${p.botMsgId} chat=${p.chatId}" } }
    }
}
