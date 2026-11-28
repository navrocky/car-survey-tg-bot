import bot.BotContext
import bot.registerGroupCommands
import config.Config
import db.createDatabase
import dev.shivathapaa.logger.api.LogLevel
import dev.shivathapaa.logger.api.LoggerFactory
import dev.shivathapaa.logger.core.LoggerConfig
import dev.shivathapaa.logger.formatters.LogFormatters
import dev.shivathapaa.logger.sink.ConsoleSink
import kotlinx.coroutines.runBlocking
import kotlin.system.exitProcess
import telegram.LongPoller
import telegram.TelegramClient
import telegram.UpdateRouter

fun main() = runBlocking {
    val config = Config()
    val logLevel = try {LogLevel.valueOf(config.logLevel.uppercase()) } catch(_: IllegalArgumentException) {
        error("<b21ea41f> Unknown LOG_LEVEL '${config.logLevel}', expected: ${LogLevel.entries.joinToString(",")}")
    }
    LoggerFactory.install(
        LoggerConfig.Builder()
            .minLevel(logLevel)
            .addSink(ConsoleSink(LogFormatters.pretty(showEmoji = true, includeTimestamp = true)))
            .build()
    )
    val logger = LoggerFactory.get("Main")

    try {
        logger.info { "<a3f1c892> Starting car-survey-tg-bot" }
        logger.info { "<b1d4e792> Config: db=${config.dbDriver} url=${config.dbUrl} logLevel=${config.logLevel} pollTimeout=${config.pollTimeout}s msgDeleteDelay=${config.msgDeleteDelaySec}s" }
        logger.info { "<c2e5f841> Config: superadminIds=${if (config.superadminIds.isEmpty()) "(none)" else config.superadminIds.joinToString()}" }

        val db = createDatabase(config)
        logger.info { "<7d4e2b10> Database ready" }

        val tg = TelegramClient(config.botToken)
        val me = tg.getMe()
        logger.info { "<c5f8a034> Bot: @${me.username} (${me.firstName})" }

        registerGroupCommands(tg)

        val ctx = BotContext(db, tg, config, botId = me.id, scope = this)
        val router = UpdateRouter(ctx)
        val poller = LongPoller(tg, router::handle, config.pollTimeout)

        poller.run()
        tg.close()

    } catch (e: Exception) {
        logger.error(throwable = e) { "<1e7b3d96> Fatal error: ${e.message}" }
        // Ненулевой код, чтобы Docker/systemd перезапустили бота
        exitProcess(1)
    }
}
