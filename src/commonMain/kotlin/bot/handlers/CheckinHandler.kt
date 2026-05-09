package bot.handlers

import bot.BotContext
import dev.shivathapaa.logger.api.LoggerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.GlobalScope
import telegram.InlineButton
import telegram.InlineKeyboard
import telegram.TgMessage

class CheckinHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("CheckinHandler")

    // /checkin в группе: бот отвечает кнопкой с deep-link и удаляет сообщение через 30 сек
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

        // payload: checkin_<chatId>_<senderId> — уникален для каждого вызова
        val url = "https://t.me/${ctx.config.botUsername}?start=checkin_${msg.chat.id}_$senderId"

        val reply = ctx.tg.sendMessage(
            chatId = msg.chat.id,
            text = "$senderMention, зарегистрируй свой <b>${model?.name ?: "автомобиль"}</b>:",
            markup = InlineKeyboard(
                listOf(listOf(InlineButton(text = "🚗 Зарегистрироваться", url = url)))
            ),
            disableNotification = true,
        )

        // Удаляем оба сообщения через 30 секунд, чтобы не засорять чат
        val checkinMsgId = msg.messageId
        val replyMsgId = reply.messageId
        val chatId = msg.chat.id
        GlobalScope.launch {
            delay(30_000)
            runCatching { ctx.tg.deleteMessage(chatId, checkinMsgId) }
            runCatching { ctx.tg.deleteMessage(chatId, replyMsgId) }
        }
    }
}
