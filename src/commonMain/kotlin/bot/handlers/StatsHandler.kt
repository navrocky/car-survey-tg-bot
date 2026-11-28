package bot.handlers

import bot.BotContext
import bot.Keyboards
import bot.Strings
import dev.shivathapaa.logger.api.LoggerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import repo.Chat
import telegram.Ephemeral
import telegram.InlineButton
import telegram.InlineKeyboard
import telegram.TgCallbackQuery
import telegram.TgMessage
import telegram.isFromAnonymousAdmin
import telegram.isGroup
import telegram.topicId
import util.escapeHtml
import kotlin.time.Duration.Companion.seconds

private const val TOP_SIZE = 5

class StatsHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("StatsHandler")

    // Статистика по модели или по одной группе
    private data class View(val text: String, val markup: InlineKeyboard?)

    private data class Summary(val total: Long, val cities: String, val mods: String, val moreCities: Boolean)

    suspend fun handleStats(msg: TgMessage) {
        val chatId = msg.chat.id
        val isGroup = msg.chat.type == "group" || msg.chat.type == "supergroup"
        logger.debug { "<83e0c6f2> Stats requested chat=$chatId isGroup=$isGroup user=${msg.from?.id}" }
        if (isGroup) handleGroupStats(msg) else handlePrivateStats(msg)
    }

    // Для всех в группе статистику постят только админы, остальные видят её одни (или получают в личку)
    private suspend fun handleGroupStats(msg: TgMessage) {
        val chat = ctx.chatRepo.findById(msg.chat.id)
        if (chat == null) {
            val s = ctx.stringsFor(null)
            if (ctx.replyEphemeral(msg, s.chatNotConfiguredStats)) return
            ctx.tg.sendMessage(msg.chat.id, s.chatNotConfiguredStats, threadId = msg.topicId())
            return
        }
        val user = msg.from ?: return
        // Скрытая команда остаётся скрытой и для администраторов.
        if (msg.ephemeralMessageId != null) {
            val s = ctx.stringsFor(user.languageCode ?: chat.lang)
            val view = statsView(chat.carModelId, s, localChat = chat, inGroup = true)
            ctx.replyEphemeral(msg, view.text, view.markup)
            return
        }
        if (msg.isFromAnonymousAdmin() || ctx.isChatAdmin(chat.id, user.id)) {
            val s = ctx.stringsFor(chat.lang)
            showStats(chat.id, chat.carModelId, s, localChat = chat, threadId = msg.topicId())
            return
        }

        // Telegram не всегда сообщает язык пользователя — тогда отвечаем на языке группы
        val userStrings = ctx.stringsFor(user.languageCode ?: chat.lang)
        if (msg.messageId != 0) {
            runCatching { ctx.tg.deleteMessage(chat.id, msg.messageId) }
                .onFailure { logger.debug { "<6c1e9b48> Cannot delete /stats cmd msg=${msg.messageId} chat=${chat.id} (no permission)" } }
        }
        val sentToPrivate = runCatching {
            showStats(user.id, chat.carModelId, userStrings, localChat = chat)
        }.isSuccess
        if (sentToPrivate) return

        // Личка с ботом ещё не открыта — даём ссылку и убираем сообщение через некоторое время
        val s = ctx.stringsFor(chat.lang)
        val url = "https://t.me/${ctx.config.botUsername}?start=stats_${chat.id}"
        val prompt = ctx.tg.sendMessage(
            chatId = chat.id,
            text = s.statsOpenPrivatePrompt(user.mention),
            markup = InlineKeyboard(listOf(listOf(InlineButton(s.btnOpenStats, url = url)))),
            disableNotification = true,
            threadId = msg.topicId(),
        )
        ctx.scope.launch {
            delay(ctx.config.msgDeleteDelaySec.seconds)
            runCatching { ctx.tg.deleteMessage(chat.id, prompt.messageId) }
                .onFailure { logger.warn(throwable = it) { "<b25d7e90> Failed to delete stats prompt msg=${prompt.messageId} chat=${chat.id}" } }
        }
    }

    // /stats в личке: статистика модели и кнопки групп, где пользователь учтён
    private suspend fun handlePrivateStats(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        val s = ctx.stringsFor(msg.from.languageCode)
        val owners = ctx.ownerRepo.findAllByUser(userId)
        when {
            owners.isEmpty() -> ctx.tg.sendMessage(userId, s.noCarsForStats)
            owners.size == 1 -> {
                val modelId = owners.first().carModelId
                showStats(userId, modelId, s, groups = groupsOf(userId, modelId))
            }
            else -> {
                val models = owners.mapNotNull { ctx.carModelRepo.findById(it.carModelId) }
                val rows = models.map { listOf(InlineButton(it.name, callbackData = "stats_model:${it.id}")) }
                ctx.tg.sendMessage(
                    chatId = userId,
                    text = s.chooseModelForStats,
                    markup = InlineKeyboard(rows),
                )
            }
        }
    }

    suspend fun onModelSelected(cb: TgCallbackQuery, carModelId: Long) {
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.tg.answerCallbackQuery(cb.id)
        showStats(
            cb.from.id, carModelId, s,
            groups = groupsOf(cb.from.id, carModelId),
            editMessageId = cb.message?.messageId,
        )
    }

    // Callback: статистика группы (из лички пользователя или из админ-панели)
    suspend fun onChatStats(cb: TgCallbackQuery, chatId: Long) {
        ctx.tg.answerCallbackQuery(cb.id)
        showChatStats(cb.from.id, chatId, ctx.stringsFor(cb.from.languageCode))
    }

    // Статистика группы в личку — только тем, кому она доступна
    suspend fun showChatStats(userId: Long, chatId: Long, s: Strings) {
        val chat = ctx.chatRepo.findById(chatId)
        if (chat == null) {
            ctx.tg.sendMessage(userId, s.chatNotConfiguredPrivate)
            return
        }
        if (!ctx.canViewChatStats(chat, userId)) {
            logger.info { "<2f7c4a1e> Chat stats rejected chat=$chatId user=$userId" }
            ctx.tg.sendMessage(userId, s.statsNoAccess)
            return
        }
        showStats(userId, chat.carModelId, s, localChat = chat)
    }

    suspend fun onFullCities(cb: TgCallbackQuery, carModelId: Long, chatId: Long?) {
        val chat = chatId?.let { ctx.chatRepo.findById(it) }
        val s = ctx.stringsFor(cb.from.languageCode ?: chat?.lang)
        if (chatId != null) {
            if (chat == null || !ctx.canViewChatStats(chat, cb.from.id)) {
                ctx.tg.answerCallbackQuery(cb.id, s.statsNoAccess, showAlert = true)
                return
            }
        }
        val cities = ctx.statsRepo.byCities(carModelId, chatId)
        val model = ctx.carModelRepo.findById(carModelId)
        val text = buildString {
            append(s.allCitiesHeader(model?.name ?: "?"))
            cities.forEachIndexed { i, it -> append("${i + 1}. ${it.city.escapeHtml()} — ${it.count}\n") }
        }
        // Нажали в группе — показываем там же, но только нажавшему; иначе (и при неудаче) — в личку
        val groupMessage = cb.message?.takeIf { it.isGroup() }
        val shownInGroup = groupMessage != null && runCatching {
            ctx.tg.sendMessage(
                chatId = groupMessage.chat.id,
                text = text,
                threadId = groupMessage.topicId(), // без темы ответ уходит в General
                ephemeral = Ephemeral(callbackQueryId = cb.id),
            )
        }.isSuccess
        ctx.tg.answerCallbackQuery(cb.id)
        if (!shownInGroup) ctx.tg.sendMessage(chatId = cb.from.id, text = text)
    }

    private suspend fun groupsOf(userId: Long, carModelId: Long): List<Pair<Long, String>> =
        ctx.chatOwnerRepo.chatIdsOfUser(userId, carModelId).map { id -> id to titleOf(id) }

    private suspend fun titleOf(chatId: Long): String =
        ctx.chatRepo.findById(chatId)?.title?.takeIf { it.isNotBlank() } ?: ctx.chatDisplayTitle(chatId)

    private suspend fun summary(carModelId: Long, chatId: Long?, s: Strings): Summary {
        val total = ctx.ownerRepo.countByModel(carModelId, chatId)
        val cities = ctx.statsRepo.byCities(carModelId, chatId)
        val mods = ctx.statsRepo.byModifications(carModelId, chatId)

        val citiesText = cities.take(TOP_SIZE).joinToString("\n") { "🏙 ${it.city.escapeHtml()} — ${it.count}" }
            .ifEmpty { s.noData }
        val modsText = mods.take(TOP_SIZE).joinToString("\n") { m ->
            val pct = if (total > 0) (m.count * 100 / total) else 0
            "${m.modification.escapeHtml()} — ${m.count} ($pct%)"
        }.ifEmpty { s.noData }
        val moreCities = if (cities.size > TOP_SIZE) s.moreCity(cities.size - TOP_SIZE) else ""

        return Summary(total, "$citiesText$moreCities", modsText, cities.size > TOP_SIZE)
    }

    private suspend fun showStats(
        targetId: Long,
        carModelId: Long,
        s: Strings,
        localChat: Chat? = null,
        groups: List<Pair<Long, String>> = emptyList(),
        editMessageId: Int? = null,
        threadId: Int? = null,
    ) {
        val view = statsView(carModelId, s, localChat, groups, inGroup = targetId == localChat?.id)
        logger.info { "<1a7d4b90> Showing stats model=$carModelId to chat=$targetId" }

        if (editMessageId != null) {
            ctx.tg.editMessageText(chatId = targetId, messageId = editMessageId, text = view.text, markup = view.markup)
        } else {
            ctx.tg.sendMessage(chatId = targetId, text = view.text, markup = view.markup, threadId = threadId)
        }
    }

    // localChat задан — показываем статистику группы и общую; если они не отличаются, только группы.
    // inGroup — сообщение увидят в самой этой группе
    private suspend fun statsView(
        carModelId: Long,
        s: Strings,
        localChat: Chat? = null,
        groups: List<Pair<Long, String>> = emptyList(),
        inGroup: Boolean = false,
    ): View {
        val modelName = ctx.carModelRepo.findById(carModelId)?.name ?: "?"
        val global = summary(carModelId, null, s)
        val local = localChat?.let { summary(carModelId, it.id, s) }

        // Участники группы — часть всех владельцев модели, поэтому равенство итогов означает совпадение
        val onlyLocal = local != null && local.total == global.total
        val text = if (local == null || onlyLocal) {
            val single = local ?: global
            s.statsMessage(modelName, single.total, single.cities, single.mods)
        } else {
            s.statsPair(
                modelName,
                s.statsSection(s.statsLocalHeader(titleOf(localChat.id), local.total), local.cities, local.mods),
                s.statsSection(s.statsGlobalHeader(global.total), global.cities, global.mods),
            )
        }
        val markup = Keyboards.stats(
            carModelId,
            localChatId = localChat?.id,
            localMore = local?.moreCities == true,
            globalMore = !onlyLocal && global.moreCities,
            groups = groups,
            peopleChatId = localChat?.id?.takeIf { inGroup && local != null && local.total > 0 },
            s = s,
        )
        return View(text, markup)
    }
}
