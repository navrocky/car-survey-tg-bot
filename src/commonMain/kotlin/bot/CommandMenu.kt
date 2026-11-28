package bot

import dev.shivathapaa.logger.api.LoggerFactory
import telegram.BotCommand
import telegram.TelegramClient

// Меню команд: каждый видит только то, что ему доступно. Меню лишь прячет команды —
// права всё равно проверяются при выполнении. Ошибки здесь не мешают работе бота.
class CommandMenu(private val tg: TelegramClient) {
    private val logger = LoggerFactory.get("CommandMenu")

    // null — язык по умолчанию для всех остальных
    private val languages = listOf(null to EnStrings, "ru" to RuStrings)

    suspend fun registerDefaults(superAdminIds: Collection<Long>) {
        // Команды в группах эфемерные: саму команду видят только отправитель и бот.
        // Список для админов групп Telegram показывает им вместо общего.
        set("all_group_chats") { listOf(checkin(it), who(it), city(it), stats(it)) }
        set("all_chat_administrators") { listOf(setup(it), checkin(it), who(it), city(it), stats(it)) }
        set("all_private_chats") { privateCommands(it) }
        superAdminIds.forEach { showAdminMenu(it) }
    }

    // Личное меню с /admin. Общего списка «админы какой-нибудь группы» в Telegram нет,
    // поэтому задаём его каждому такому пользователю отдельно
    suspend fun showAdminMenu(userId: Long) =
        set("chat", userId) { privateCommands(it) + BotCommand("admin", it.cmdAdmin) }

    // Права сняты — возвращаем пользователю общее меню
    suspend fun hideAdminMenu(userId: Long) {
        languages.forEach { (lang, _) ->
            runCatching { tg.deleteMyCommands("chat", userId, lang) }
                .onFailure { logger.warn { "<e81f4a2c> Cannot reset commands user=$userId lang=${lang ?: "default"}: ${it.message}" } }
        }
    }

    private suspend fun set(scope: String, chatId: Long? = null, commands: (Strings) -> List<BotCommand>) {
        languages.forEach { (lang, s) ->
            runCatching { tg.setMyCommands(commands(s), scope, chatId, lang) }
                .onFailure {
                    logger.warn { "<c47b2d89> Cannot register commands scope=$scope chat=$chatId lang=${lang ?: "default"}: ${it.message}" }
                }
        }
    }

    private fun setup(s: Strings) = BotCommand("setup", s.cmdSetup, isEphemeral = true)
    private fun checkin(s: Strings) = BotCommand("checkin", s.cmdCheckin, isEphemeral = true)
    private fun who(s: Strings) = BotCommand("who", s.cmdWho, isEphemeral = true)
    private fun city(s: Strings) = BotCommand("city", s.cmdCity, isEphemeral = true)
    private fun stats(s: Strings) = BotCommand("stats", s.cmdStats, isEphemeral = true)

    private fun privateCommands(s: Strings) =
        listOf(BotCommand("me", s.cmdMe), BotCommand("stats", s.cmdStats))
}
