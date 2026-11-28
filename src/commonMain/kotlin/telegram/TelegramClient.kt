package telegram

import dev.shivathapaa.logger.api.LoggerFactory
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.*
import io.ktor.client.engine.curl.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.*
import util.env

class TelegramApiException(message: String) : Exception(message)

class TelegramClient(token: String) {

    private val logger = LoggerFactory.get("TelegramClient")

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
            caInfo = detectCaBundlePath()
            // Tell Ktor about the proxy explicitly so it sets CURLOPT_SUPPRESS_CONNECT_HEADERS,
            // preventing proxy CONNECT response headers from leaking into the actual response headers.
            val httpsProxy = env("HTTPS_PROXY") ?: env("https_proxy")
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
        threadId: Int? = null,
        ephemeral: Ephemeral? = null,
    ): TgMessage = withPlainTextFallback(parseMode) { mode ->
        post<TgMessage>("sendMessage") {
            put("chat_id", chatId)
            if (threadId != null) put("message_thread_id", threadId)
            put("text", text)
            if (mode != null) put("parse_mode", mode)
            if (markup != null) put("reply_markup", json.encodeToString(InlineKeyboard.serializer(), markup))
            if (disableNotification) put("disable_notification", true)
            if (ephemeral != null) {
                put("ephemeral_message_parameters", buildJsonObject {
                    ephemeral.receiverId?.let { put("receiver_user_id", it) }
                    ephemeral.callbackQueryId?.let { put("callback_query_id", it) }
                })
                ephemeral.replyToId?.let { id ->
                    put("reply_parameters", buildJsonObject { put("ephemeral_message_id", id) })
                }
            }
        }
    }

    suspend fun editMessageText(
        chatId: Long,
        messageId: Int,
        text: String,
        markup: InlineKeyboard? = null,
        parseMode: String? = "HTML",
    ): TgMessage = withPlainTextFallback(parseMode) { mode ->
        post<TgMessage>("editMessageText") {
            put("chat_id", chatId)
            put("message_id", messageId)
            put("text", text)
            if (mode != null) put("parse_mode", mode)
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

    suspend fun getChat(chatId: Long): TgChat {
        return post<TgChat>("getChat") {
            put("chat_id", chatId)
        }
    }

    // chatId нужен только для scopeType = "chat"
    suspend fun setMyCommands(
        commands: List<BotCommand>,
        scopeType: String,
        chatId: Long? = null,
        languageCode: String? = null,
    ) {
        post<Boolean>("setMyCommands") {
            put("commands", json.encodeToString(ListSerializer(BotCommand.serializer()), commands))
            put("scope", commandScope(scopeType, chatId))
            if (languageCode != null) put("language_code", languageCode)
        }
    }

    suspend fun deleteMyCommands(scopeType: String, chatId: Long? = null, languageCode: String? = null) {
        post<Boolean>("deleteMyCommands") {
            put("scope", commandScope(scopeType, chatId))
            if (languageCode != null) put("language_code", languageCode)
        }
    }

    private fun commandScope(type: String, chatId: Long?) = buildJsonObject {
        put("type", type)
        if (chatId != null) put("chat_id", chatId)
    }

    suspend fun getChatAdministrators(chatId: Long): List<TgChatMember> {
        return post<List<TgChatMember>>("getChatAdministrators") {
            put("chat_id", chatId)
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

    // Страховка: если Telegram не смог разобрать разметку, отправляем тот же текст без неё
    private suspend fun <T> withPlainTextFallback(parseMode: String?, request: suspend (String?) -> T): T =
        try {
            request(parseMode)
        } catch (e: TelegramApiException) {
            if (parseMode == null || e.message?.contains("can't parse entities") != true) throw e
            logger.warn { "<8b4f1d63> Cannot parse $parseMode markup, resending as plain text: ${e.message}" }
            request(null)
        }

    private fun Any.short() = if (this is String && length > 100) "${take(100)}…" else toString()

    private suspend inline fun <reified T> get(method: String): T {
        logger.debug { "<d9751a3c> → GET $method" }
        val response = try {
            http.get("$base/$method")
        } catch (e: Exception) {
            logger.error(throwable = e) { "<b4c2e861> ← GET $method network error: ${e.message}" }
            throw e
        }
        if (!response.status.isSuccess()) {
            val msg = "<05f3a719> Telegram $method HTTP ${response.status.value}"
            logger.error { msg }
            throw TelegramApiException(msg)
        }
        val body = response.body<TgResponse<T>>()
        if (body.result == null) {
            throw TelegramApiException("<7a1f3b54> Telegram $method failed: ${body.description}")
        }
        logger.debug { "<2c6e8d30> ← GET $method ok" }
        return body.result
    }

    private suspend inline fun <reified T> post(
        method: String,
        crossinline params: MutableMap<String, Any>.() -> Unit = {},
    ): T {
        val rawParams = buildMap<String, Any> { params() }
        logger.debug { "<91b5f047> → POST $method ${rawParams.entries.joinToString(", ") { "${it.key}=${it.value.short()}" }}" }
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
        val response = try {
            http.post("$base/$method") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        } catch (e: Exception) {
            logger.error(throwable = e) { "<4d7a2e83> ← POST $method network error: ${e.message}" }
            throw e
        }
        if (!response.status.isSuccess()) {
            // Причина ошибки лежит в теле ответа
            val description = runCatching { response.body<TgResponse<JsonElement>>().description }.getOrNull()
            val msg = "<c0f9b162> Telegram $method HTTP ${response.status.value}: $description"
            logger.error { msg }
            throw TelegramApiException(msg)
        }
        val tgResponse = response.body<TgResponse<T>>()
        if (tgResponse.result == null) {
            throw TelegramApiException("<38a4d7e5> Telegram $method failed: ${tgResponse.description}")
        }
        logger.debug { "<a5e3d079> ← POST $method ok" }
        return tgResponse.result
    }

    fun close() = http.close()
}
