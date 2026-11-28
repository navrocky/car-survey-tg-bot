package bot

import dev.shivathapaa.logger.api.LoggerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import repo.Chat
import telegram.InlineButton
import telegram.InlineKeyboard
import telegram.TgMessage
import telegram.TgUser
import telegram.commandName
import telegram.isFromAnonymousAdmin
import telegram.topicId
import kotlin.time.Duration.Companion.seconds

// Ответ на команду в группе, который должен увидеть только спросивший.
// Эфемерной команде отвечаем только эфемерно (см. replyEphemeral), обычной — в личку
class PrivateReply(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("PrivateReply")

    // Анонимному админу ни эфемерного, ни личного сообщения не отправить — text уходит прямо в группу
    // и потом удаляется, поэтому для него вызывающий не должен включать туда чужие данные без нужды
    suspend fun send(msg: TgMessage, chat: Chat, sender: TgUser, text: String, markup: InlineKeyboard? = null) {
        if (ctx.replyEphemeral(msg, text, markup)) return
        val command = msg.commandName() ?: ""
        // У эфемерной команды id 0 — удалять нечего
        if (msg.messageId != 0) {
            runCatching { ctx.tg.deleteMessage(chat.id, msg.messageId) }
                .onFailure { logger.debug { "<457e27b3> Cannot delete /$command cmd msg=${msg.messageId} chat=${chat.id} (no permission)" } }
        }
        if (msg.isFromAnonymousAdmin()) {
            sendTemporary(chat.id, msg.topicId(), text, markup)
            return
        }
        if (runCatching { ctx.tg.sendMessage(sender.id, text, markup) }.isSuccess) return

        // Личка с ботом ещё не открыта — просим открыть и повторить
        val prompt = ctx.stringsFor(chat.lang).openBotPrompt(sender.mention, command)
        val buttonText = ctx.stringsFor(sender.languageCode ?: chat.lang).btnOpenBot
        val url = "https://t.me/${ctx.config.botUsername}"
        sendTemporary(
            chatId = chat.id,
            threadId = msg.topicId(),
            text = prompt,
            markup = InlineKeyboard(listOf(listOf(InlineButton(buttonText, url = url)))),
        )
    }

    // Сообщение в группу, которое удаляется через некоторое время
    private suspend fun sendTemporary(chatId: Long, threadId: Int?, text: String, markup: InlineKeyboard?) {
        val sent = ctx.tg.sendMessage(
            chatId = chatId,
            text = text,
            markup = markup,
            disableNotification = true,
            threadId = threadId,
        )
        ctx.scope.launch {
            delay(ctx.config.msgDeleteDelaySec.seconds)
            runCatching { ctx.tg.deleteMessage(chatId, sent.messageId) }
                .onFailure { logger.warn(throwable = it) { "<c2640a21> Failed to delete command reply msg=${sent.messageId} chat=$chatId" } }
        }
    }
}
