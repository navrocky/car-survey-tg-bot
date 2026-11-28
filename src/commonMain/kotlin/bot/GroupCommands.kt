package bot

import dev.shivathapaa.logger.api.LoggerFactory
import telegram.BotCommand
import telegram.TelegramClient

private val logger = LoggerFactory.get("GroupCommands")

// Команды в группах объявляем эфемерными: саму команду видят только отправитель и бот,
// и удалять её из чата не нужно. Ошибка регистрации не мешает работе бота.
suspend fun registerGroupCommands(tg: TelegramClient) {
    // null — язык по умолчанию для всех остальных
    listOf(null to EnStrings, "ru" to RuStrings).forEach { (lang, s) ->
        val commands = listOf(
            BotCommand("setup", s.cmdSetup, isEphemeral = true),
            BotCommand("checkin", s.cmdCheckin, isEphemeral = true),
            BotCommand("stats", s.cmdStats, isEphemeral = true),
        )
        runCatching { tg.setMyCommands(commands, scopeType = "all_group_chats", languageCode = lang) }
            .onFailure { logger.warn { "<c47b2d89> Cannot register group commands lang=${lang ?: "default"}: ${it.message}" } }
    }
}
