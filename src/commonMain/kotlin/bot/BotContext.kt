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
}
