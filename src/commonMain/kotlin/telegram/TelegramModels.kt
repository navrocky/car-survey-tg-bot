package telegram

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TgResponse<T>(
    val ok: Boolean,
    val result: T? = null,
    val description: String? = null,
)

@Serializable
data class TgUpdate(
    @SerialName("update_id") val updateId: Long,
    val message: TgMessage? = null,
    @SerialName("callback_query") val callbackQuery: TgCallbackQuery? = null,
)

@Serializable
data class TgMessage(
    @SerialName("message_id") val messageId: Int,
    val date: Long? = null,
    val from: TgUser? = null,
    val chat: TgChat,
    val text: String? = null,
    @SerialName("new_chat_members") val newChatMembers: List<TgUser>? = null,
    @SerialName("message_thread_id") val messageThreadId: Int? = null,
    @SerialName("is_topic_message") val isTopicMessage: Boolean = false,
    // Заполнено у эфемерных сообщений (видны только одному участнику и боту); messageId у них 0
    @SerialName("ephemeral_message_id") val ephemeralMessageId: Int? = null,
    // Заполнено, если сообщение отправлено от имени чата (анонимный админ группы)
    @SerialName("sender_chat") val senderChat: TgChat? = null,
    // Группа превращена в супергруппу (например, при включении тем) — у неё новый id.
    // migrate_to_chat_id приходит в старую группу, migrate_from_chat_id — в новую супергруппу.
    @SerialName("migrate_to_chat_id") val migrateToChatId: Long? = null,
    @SerialName("migrate_from_chat_id") val migrateFromChatId: Long? = null,
    @SerialName("reply_to_message") val replyToMessage: TgMessage? = null,
    val entities: List<TgMessageEntity>? = null,
)

@Serializable
data class TgMessageEntity(
    val type: String,
    val offset: Int,
    val length: Int,
    // Заполнено только для type == "text_mention" — упоминания пользователя без username
    val user: TgUser? = null,
)

@Serializable
data class TgChat(
    val id: Long,
    val type: String,
    val title: String? = null,
    val username: String? = null,
)

@Serializable
data class TgUser(
    val id: Long,
    @SerialName("is_bot") val isBot: Boolean = false,
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String? = null,
    val username: String? = null,
    @SerialName("language_code") val languageCode: String? = null,
) {
    val displayName: String get() = listOfNotNull(firstName, lastName).joinToString(" ")
    val mention: String get() = if (username != null) "@$username" else displayName
}

@Serializable
data class TgCallbackQuery(
    val id: String,
    val from: TgUser,
    val message: TgMessage? = null,
    val data: String? = null,
)

@Serializable
data class InlineKeyboard(
    @SerialName("inline_keyboard") val rows: List<List<InlineButton>>,
)

@Serializable
data class InlineButton(
    val text: String,
    @SerialName("callback_data") val callbackData: String? = null,
    val url: String? = null,
)

@Serializable
data class BotCommand(
    val command: String,
    val description: String,
    @SerialName("is_ephemeral") val isEphemeral: Boolean = false,
)

// Адресат эфемерного сообщения. Не будучи админом, бот может отправить его только в течение 15 секунд:
// ответом на эфемерную команду (receiverId + replyToId) или на нажатие кнопки (callbackQueryId)
data class Ephemeral(
    val receiverId: Long? = null,
    val replyToId: Int? = null,
    val callbackQueryId: String? = null,
)

@Serializable
data class TgChatMember(
    val user: TgUser,
    val status: String,
    // Заполняется только для status == "restricted"
    @SerialName("is_member") val isMember: Boolean? = null,
) {
    val isAdmin: Boolean get() = status == "administrator" || status == "creator"
    val isInChat: Boolean get() = isAdmin || status == "member" || (status == "restricted" && isMember == true)
}

fun TgMessage.isPrivate() = chat.type == "private"
fun TgMessage.isGroup() = chat.type == "group" || chat.type == "supergroup"

// Id темы (топика) форум-группы, в которой написано сообщение; null — General или обычная группа.
// В обычных группах message_thread_id бывает и у ответов (ветка реплаев), поэтому смотрим на is_topic_message.
fun TgMessage.topicId(): Int? = if (isTopicMessage) messageThreadId else null

// Анонимный администратор пишет от имени самой группы
fun TgMessage.isFromAnonymousAdmin() = senderChat?.id == chat.id
fun TgMessage.commandName(): String? =
    text?.takeIf { it.startsWith("/") }
        ?.removePrefix("/")
        ?.substringBefore("@")
        ?.substringBefore(" ")
        ?.lowercase()
