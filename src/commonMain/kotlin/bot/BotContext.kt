package bot

import bot.handlers.*
import config.Config
import io.github.smyrgeorge.sqlx4k.Driver
import kotlinx.coroutines.CoroutineScope
import repo.*
import telegram.TelegramClient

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

    // Администратор (или создатель) группы, либо суперадмин бота
    suspend fun isChatAdmin(chatId: Long, userId: Long): Boolean =
        isSuperAdmin(userId) || runCatching { tg.getChatMember(chatId, userId).isAdmin }.getOrDefault(false)

    // Настроенные группы, которыми пользователь может управлять
    suspend fun adminChatsOf(userId: Long): List<Chat> =
        chatRepo.findAll().filter { isChatAdmin(it.id, userId) }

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
