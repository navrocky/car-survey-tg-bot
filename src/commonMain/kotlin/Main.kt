import bot.BotContext
import config.Config
import db.createDatabase
import dev.shivathapaa.logger.api.LogLevel
import dev.shivathapaa.logger.api.LoggerFactory
import dev.shivathapaa.logger.core.LoggerConfig
import dev.shivathapaa.logger.formatters.LogFormatters
import dev.shivathapaa.logger.sink.ConsoleSink
import kotlinx.coroutines.runBlocking
import telegram.LongPoller
import telegram.TelegramClient
import telegram.UpdateRouter

fun main() = runBlocking {
    LoggerFactory.install(
        LoggerConfig.Builder()
            .minLevel(LogLevel.DEBUG)
            .addSink(ConsoleSink(LogFormatters.pretty(showEmoji = true, includeTimestamp = true)))
            .build()
    )
    val logger = LoggerFactory.get("Main")

    try {
        val config = Config()
        logger.info { "Starting car-survey-tg-bot (DB: ${config.dbDriver})" }

        val db = createDatabase(config)
        logger.info { "Database ready" }

        val tg = TelegramClient(config.botToken)
        val me = tg.getMe()
        logger.info { "Bot: @${me.username} (${me.firstName})" }

        val ctx = BotContext(db, tg, config, botId = me.id)
        val router = UpdateRouter(ctx)
        val poller = LongPoller(tg, router::handle, config.pollTimeout)

        poller.run()
        tg.close()

    } catch (e: Exception) {
        logger.error(throwable = e) { "Fatal error: ${e.message}" }
    }
}
