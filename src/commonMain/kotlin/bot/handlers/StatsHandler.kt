package bot.handlers

import bot.BotContext
import bot.Keyboards
import bot.Strings
import dev.shivathapaa.logger.api.LoggerFactory
import telegram.TgCallbackQuery
import telegram.TgMessage
import telegram.topicId
import util.escapeHtml

class StatsHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("StatsHandler")

    suspend fun handleStats(msg: TgMessage) {
        val chatId = msg.chat.id
        val isGroup = msg.chat.type == "group" || msg.chat.type == "supergroup"
        logger.debug { "<83e0c6f2> Stats requested chat=$chatId isGroup=$isGroup user=${msg.from?.id}" }

        if (isGroup) {
            val chat = ctx.chatRepo.findById(chatId)
            if (chat == null) {
                val s = ctx.stringsFor(null)
                ctx.tg.sendMessage(chatId, s.chatNotConfiguredStats, threadId = msg.topicId())
                return
            }
            val s = ctx.stringsFor(chat.lang)
            showStats(chatId, chat.carModelId, s, threadId = msg.topicId())
        } else {
            val userId = msg.from?.id ?: return
            val s = ctx.stringsFor(msg.from.languageCode)
            val owners = ctx.ownerRepo.findAllByUser(userId)
            when {
                owners.isEmpty() -> ctx.tg.sendMessage(userId, s.noCarsForStats)
                owners.size == 1 -> showStats(userId, owners.first().carModelId, s)
                else -> {
                    val models = owners.mapNotNull { ctx.carModelRepo.findById(it.carModelId) }
                    val rows = models.map { listOf(telegram.InlineButton(it.name, callbackData = "stats_model:${it.id}")) }
                    ctx.tg.sendMessage(
                        chatId = userId,
                        text = s.chooseModelForStats,
                        markup = telegram.InlineKeyboard(rows),
                    )
                }
            }
        }
    }

    suspend fun onModelSelected(cb: TgCallbackQuery, carModelId: Long) {
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.tg.answerCallbackQuery(cb.id)
        showStats(cb.from.id, carModelId, s, editMessageId = cb.message?.messageId)
    }

    suspend fun onFullCities(cb: TgCallbackQuery, carModelId: Long) {
        val s = ctx.stringsFor(cb.from.languageCode)
        val cities = ctx.statsRepo.byCities(carModelId)
        val model = ctx.carModelRepo.findById(carModelId)
        val text = buildString {
            append(s.allCitiesHeader(model?.name ?: "?"))
            cities.forEachIndexed { i, it -> append("${i + 1}. ${it.city.escapeHtml()} — ${it.count}\n") }
        }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.sendMessage(chatId = cb.from.id, text = text)
    }

    private suspend fun showStats(chatId: Long, carModelId: Long, s: Strings, editMessageId: Int? = null, threadId: Int? = null) {
        val model = ctx.carModelRepo.findById(carModelId)
        val total = ctx.ownerRepo.countByModel(carModelId)
        logger.info { "<1a7d4b90> Showing stats model=${model?.name} total=$total to chat=$chatId" }
        val cities = ctx.statsRepo.byCities(carModelId)
        val mods = ctx.statsRepo.byModifications(carModelId)

        val citiesText = cities.take(5).joinToString("\n") { "🏙 ${it.city.escapeHtml()} — ${it.count}" }
            .ifEmpty { s.noData }
        val modsText = mods.take(5).joinToString("\n") { m ->
            val pct = if (total > 0) (m.count * 100 / total) else 0
            "${m.modification.escapeHtml()} — ${m.count} ($pct%)"
        }.ifEmpty { s.noData }
        val moreCities = if (cities.size > 5) s.moreCity(cities.size - 5) else ""

        val text = s.statsMessage(model?.name ?: "?", total, "$citiesText$moreCities", modsText)

        if (editMessageId != null) {
            ctx.tg.editMessageText(
                chatId = chatId,
                messageId = editMessageId,
                text = text,
                markup = if (cities.size > 5) Keyboards.statsFull(carModelId, s) else null,
            )
        } else {
            ctx.tg.sendMessage(
                chatId = chatId,
                text = text,
                markup = if (cities.size > 5) Keyboards.statsFull(carModelId, s) else null,
                threadId = threadId,
            )
        }
    }
}
