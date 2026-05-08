package util

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.posix.getenv

@OptIn(ExperimentalForeignApi::class)
fun env(key: String): String? = getenv(key)?.toKString()

fun requireEnv(key: String, default: String? = null): String =
    env(key) ?: default ?: error("Missing required env variable: $key")
