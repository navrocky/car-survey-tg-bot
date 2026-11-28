package bot

import bot.handlers.*
import config.Config
import dev.shivathapaa.logger.api.LoggerFactory
import io.github.smyrgeorge.sqlx4k.Driver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import repo.*
import telegram.Ephemeral
import telegram.InlineKeyboard
import telegram.TelegramClient
import telegram.TgMessage
import telegram.topicId
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val ADMIN_CACHE_TTL = 60.seconds

class BotContext(
    val db: Driver,
    val tg: TelegramClient,
    val config: Config,
    val botId: Long,
    val scope: CoroutineScope,
) {
    val carModelRepo   = CarModelRepo(db)
    val modRepo        = ModificationRepo(db)
    val cityRepo       = CityRepo(db)
    val chatRepo       = ChatRepo(db)
    val ownerRepo      = OwnerRepo(db)
    val chatOwnerRepo  = ChatOwnerRepo(db)
    val statsRepo      = StatsRepo(db)
    val rollCallRepo   = RollCallRepo(db)
    val state          = StateManager()
    val commands       = CommandMenu(tg)

    val setup    = SetupHandler(this)
    val checkin  = CheckinHandler(this)
    val survey   = SurveyHandler(this)
    val admin    = AdminHandler(this)
    val profile  = ProfileHandler(this)
    val stats    = StatsHandler(this)
    val who      = WhoHandler(this)
    val city     = CityHandler(this)
    val privateReply = PrivateReply(this)

    fun isSuperAdmin(userId: Long) = config.superadminIds.contains(userId)

    private val logger = LoggerFactory.get("BotContext")

    // Кэш списков админов по чатам. Без блокировок: всё выполняется в одном потоке (runBlocking)
    private data class ChatAdmins(val ids: Set<Long>, val checkedAt: TimeMark)

    private val adminCache = mutableMapOf<Long, ChatAdmins>()

    // Администратор (или создатель) группы, либо суперадмин бота
    suspend fun isChatAdmin(chatId: Long, userId: Long): Boolean =
        isSuperAdmin(userId) || userId in chatAdminIds(chatId)

    // Берём список админов, а не getChatMember: тот гарантированно отвечает о других пользователях,
    // только если бот сам админ, а права администратора боту давать не обязательно
    private suspend fun chatAdminIds(chatId: Long): Set<Long> {
        adminCache[chatId]?.takeIf { it.checkedAt.elapsedNow() < ADMIN_CACHE_TTL }?.let { return it.ids }
        // Ошибку запроса не кэшируем — в следующий раз спросим снова
        val admins = runCatching { tg.getChatAdministrators(chatId) }
            .onFailure { logger.warn { "<4d81c6a2> Cannot get administrators of chat=$chatId: ${it.message}" } }
            .getOrNull() ?: return emptySet()
        val ids = admins.map { it.user.id }.toSet()
        adminCache[chatId] = ChatAdmins(ids, TimeSource.Monotonic.markNow())
        return ids
    }

    // true/false — Telegram подтвердил, состоит ли пользователь в группе; null — узнать не удалось
    suspend fun isInChat(chatId: Long, userId: Long): Boolean? =
        runCatching { tg.getChatMember(chatId, userId).isInChat }.getOrNull()

    // Кому в личке можно показать статистику группы: админам, учтённым в ней и её участникам
    suspend fun canViewChatStats(chat: Chat, userId: Long): Boolean =
        isChatAdmin(chat.id, userId) ||
            chat.id in chatOwnerRepo.chatIdsOfUser(userId, chat.carModelId) ||
            isInChat(chat.id, userId) == true

    // Настроенные группы, которыми пользователь может управлять; права запрашиваются параллельно
    suspend fun adminChatsOf(userId: Long): List<Chat> = coroutineScope {
        chatRepo.findAll()
            .map { chat -> async { chat.takeIf { isChatAdmin(it.id, userId) } } }
            .awaitAll()
            .filterNotNull()
    }

    // Доступ к общим разделам админ-панели: суперадмин или админ хотя бы одной настроенной группы
    suspend fun isAnyChatAdmin(userId: Long): Boolean =
        isSuperAdmin(userId) || adminChatsOf(userId).isNotEmpty()

    // Ответ автору эфемерной команды, видимый только ему.
    // true — эфемерная команда обработана, в том числе при ошибке отправки.
    // Скрытый запрос нельзя превращать в публичный ответ при сбое или истечении срока ответа.
    // false — обычная команда, для которой допустим обычный ответ.
    suspend fun replyEphemeral(msg: TgMessage, text: String, markup: InlineKeyboard? = null): Boolean {
        val commandId = msg.ephemeralMessageId ?: return false
        val user = msg.from?.takeUnless { it.isBot } ?: return true
        runCatching {
            tg.sendMessage(
                chatId = msg.chat.id,
                text = text,
                markup = markup,
                threadId = msg.topicId(),
                ephemeral = Ephemeral(receiverId = user.id, replyToId = commandId),
            )
        }
            .onFailure { logger.warn { "<9a3e6c14> Cannot send ephemeral reply chat=${msg.chat.id} user=${user.id}: ${it.message}" } }
        return true
    }

    fun stringsFor(languageCode: String?): Strings =
        if (languageCode?.lowercase()?.startsWith("ru") == true) RuStrings else EnStrings

    // Возвращает "Название (ID)" или "ID" если название недоступно.
    // Сначала смотрит в БД, потом спрашивает Telegram API.
    suspend fun chatDisplayTitle(chatId: Long): String {
        val stored = chatRepo.findById(chatId)?.title
        if (!stored.isNullOrBlank()) return "$stored ($chatId)"
        val fromApi = runCatching { tg.getChat(chatId).title }.getOrNull()
        return if (!fromApi.isNullOrBlank()) "$fromApi ($chatId)" else "$chatId"
    }
}
