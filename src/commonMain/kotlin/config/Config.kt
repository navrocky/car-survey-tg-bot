package config

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.getenv

@OptIn(ExperimentalForeignApi::class)
fun env(key: String, default: String? = null): String =
    getenv(key)?.toKString() ?: default ?: error("Missing required env variable: $key")

data class Config(
    val botToken: String     = env("BOT_TOKEN"),
    val botUsername: String  = env("BOT_USERNAME"),
    val dbDriver: String     = env("DB_DRIVER", "sqlite"),
    val dbUrl: String        = env("DB_URL", "sqlite://bot.db"),
    val dbUsername: String   = env("DB_USERNAME", ""),
    val dbPassword: String   = env("DB_PASSWORD", ""),
    val pollTimeout: Int     = env("POLL_TIMEOUT", "30").toInt(),
)
