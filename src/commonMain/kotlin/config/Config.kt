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
)
