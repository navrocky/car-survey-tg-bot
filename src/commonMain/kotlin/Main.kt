import bot.BotContext
import config.Config
import db.createDatabase
import kotlinx.coroutines.runBlocking
import telegram.LongPoller
import telegram.TelegramClient
import telegram.UpdateRouter

fun main() = runBlocking {
    try {
        val config = Config()
        println("Starting car-survey-tg-bot (DB: ${config.dbDriver})")

        val db = createDatabase(config)
        println("Database ready")

        val tg = TelegramClient(config.botToken)
        val me = tg.getMe()
        println("Bot: @${me.username} (${me.firstName})")

        val ctx = BotContext(db, tg, config, botId = me.id)
        val router = UpdateRouter(ctx)
        val poller = LongPoller(tg, router::handle, config.pollTimeout)

        poller.run()
        tg.close()

    } catch (e: Exception) {
        println("Error: ${e.message}")
//        e.printStackTrace()
    }
}
