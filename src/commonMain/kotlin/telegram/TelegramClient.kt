package telegram

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.*
import io.ktor.client.engine.curl.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlinx.serialization.json.*
import platform.posix.getenv

class TelegramClient(token: String) {

    private val base = "https://api.telegram.org/bot$token"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val http = HttpClient(Curl) {
        install(ContentNegotiation) {
            json(json)
        }
        engine {
            sslVerify = true
            // Use the correct CA bundle path for openSUSE (Ktor's bundled curl looks for
            // /etc/ssl/certs/ca-certificates.crt which is a Debian path, not present here)
            caInfo = "/etc/ssl/ca-bundle.pem"
            // Tell Ktor about the proxy explicitly so it sets CURLOPT_SUPPRESS_CONNECT_HEADERS,
            // preventing proxy CONNECT response headers from leaking into the actual response headers.
            @OptIn(ExperimentalForeignApi::class)
            val httpsProxy = getenv("HTTPS_PROXY")?.toKString() ?: getenv("https_proxy")?.toKString()
            if (httpsProxy != null) {
                proxy = ProxyBuilder.http(httpsProxy)
            }
        }
    }

    suspend fun getMe(): TgUser {
        return get<TgUser>("getMe")
    }

    suspend fun getUpdates(offset: Long? = null, timeout: Int = 30): List<TgUpdate> {
        return post<List<TgUpdate>>("getUpdates") {
            if (offset != null) put("offset", offset)
            put("timeout", timeout)
            put("allowed_updates", listOf("message", "callback_query"))
        }
    }

    suspend fun sendMessage(
        chatId: Long,
        text: String,
        markup: InlineKeyboard? = null,
        parseMode: String? = "HTML",
        disableNotification: Boolean = false,
    ): TgMessage {
        return post<TgMessage>("sendMessage") {
            put("chat_id", chatId)
            put("text", text)
            if (parseMode != null) put("parse_mode", parseMode)
            if (markup != null) put("reply_markup", json.encodeToString(InlineKeyboard.serializer(), markup))
            if (disableNotification) put("disable_notification", true)
        }
    }

    suspend fun editMessageText(
        chatId: Long,
        messageId: Int,
        text: String,
        markup: InlineKeyboard? = null,
        parseMode: String? = "HTML",
    ): TgMessage {
        return post<TgMessage>("editMessageText") {
            put("chat_id", chatId)
            put("message_id", messageId)
            put("text", text)
            if (parseMode != null) put("parse_mode", parseMode)
            if (markup != null) put("reply_markup", json.encodeToString(InlineKeyboard.serializer(), markup))
        }
    }

    suspend fun deleteMessage(chatId: Long, messageId: Int) {
        post<Boolean>("deleteMessage") {
            put("chat_id", chatId)
            put("message_id", messageId)
        }
    }

    suspend fun answerCallbackQuery(callbackQueryId: String, text: String? = null, showAlert: Boolean = false) {
        post<Boolean>("answerCallbackQuery") {
            put("callback_query_id", callbackQueryId)
            if (text != null) put("text", text)
            if (showAlert) put("show_alert", true)
        }
    }

    suspend fun pinChatMessage(chatId: Long, messageId: Int, disableNotification: Boolean = true) {
        post<Boolean>("pinChatMessage") {
            put("chat_id", chatId)
            put("message_id", messageId)
            put("disable_notification", disableNotification)
        }
    }

    suspend fun unpinChatMessage(chatId: Long, messageId: Int) {
        post<Boolean>("unpinChatMessage") {
            put("chat_id", chatId)
            put("message_id", messageId)
        }
    }

    suspend fun getChatMember(chatId: Long, userId: Long): TgChatMember {
        return post<TgChatMember>("getChatMember") {
            put("chat_id", chatId)
            put("user_id", userId)
        }
    }

    suspend fun sendChatAction(chatId: Long, action: String = "typing") {
        post<Boolean>("sendChatAction") {
            put("chat_id", chatId)
            put("action", action)
        }
    }

    private suspend inline fun <reified T> get(method: String): T {
        val response = http.get("$base/$method")
        val body = response.body<TgResponse<T>>()
        return body.result ?: error("Telegram $method failed: ${body.description}")
    }

    private suspend inline fun <reified T> post(
        method: String,
        crossinline params: MutableMap<String, Any>.() -> Unit = {},
    ): T {
        val rawParams = buildMap<String, Any> { params() }
        val body = buildJsonObject {
            rawParams.forEach { (key, value) ->
                when (value) {
                    is String -> put(key, value)
                    is Number -> put(key, value)
                    is Boolean -> put(key, value)
                    is List<*> -> put(key, buildJsonArray {
                        value.forEach { add(JsonPrimitive(it?.toString())) }
                    })
                    else -> put(key, value.toString())
                }
            }
        }
        val response = http.post("$base/$method") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        val tgResponse = response.body<TgResponse<T>>()
        return tgResponse.result ?: error("Telegram $method failed: ${tgResponse.description}")
    }

    fun close() = http.close()
}
