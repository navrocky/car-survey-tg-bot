package bot

import bot.handlers.*
import config.Config
import io.github.smyrgeorge.sqlx4k.Driver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import repo.*
import telegram.TelegramClient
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

    val setup    = SetupHandler(this)
    val checkin  = CheckinHandler(this)
    val survey   = SurveyHandler(this)
    val admin    = AdminHandler(this)
    val profile  = ProfileHandler(this)
    val stats    = StatsHandler(this)

    fun isSuperAdmin(userId: Long) = config.superadminIds.contains(userId)

    // Кэш ответов getChatMember. Без блокировок: всё выполняется в одном потоке (runBlocking)
    private data class AdminStatus(val isAdmin: Boolean, val checkedAt: TimeMark)

    private val adminCache = mutableMapOf<Pair<Long, Long>, AdminStatus>()

    // Администратор (или создатель) группы, либо суперадмин бота
    suspend fun isChatAdmin(chatId: Long, userId: Long): Boolean {
        if (isSuperAdmin(userId)) return true
        val key = chatId to userId
        adminCache[key]?.takeIf { it.checkedAt.elapsedNow() < ADMIN_CACHE_TTL }?.let { return it.isAdmin }
        // Ошибку запроса не кэшируем — в следующий раз спросим снова
        val isAdmin = runCatching { tg.getChatMember(chatId, userId).isAdmin }.getOrNull() ?: return false
        adminCache[key] = AdminStatus(isAdmin, TimeSource.Monotonic.markNow())
        return isAdmin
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
