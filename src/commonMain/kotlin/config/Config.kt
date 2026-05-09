package config

import util.requireEnv

data class Config(
    val botToken: String     = requireEnv("BOT_TOKEN"),
    val botUsername: String  = requireEnv("BOT_USERNAME"),
    val dbDriver: String     = requireEnv("DB_DRIVER", "sqlite"),
    val dbUrl: String        = requireEnv("DB_URL", "sqlite://bot.db"),
    val dbUsername: String   = requireEnv("DB_USERNAME", ""),
    val dbPassword: String   = requireEnv("DB_PASSWORD", ""),
    val pollTimeout: Int     = requireEnv("POLL_TIMEOUT", "30").toInt(),
    val msgDeleteDelaySec: Long = requireEnv("MSG_DELETE_DELAY_SEC", "30").toLong(),
    val superadminIds: Set<Long> = requireEnv("SUPERADMIN_IDS", "")
        .split(",").mapNotNull { it.trim().toLongOrNull() }.toSet(),
    val logLevel: String = requireEnv("LOG_LEVEL", "INFO"),
)
