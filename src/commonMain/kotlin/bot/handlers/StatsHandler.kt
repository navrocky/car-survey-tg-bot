package bot.handlers

import bot.BotContext
import bot.Keyboards
import dev.shivathapaa.logger.api.LoggerFactory
import telegram.TgCallbackQuery
import telegram.TgMessage

class StatsHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("StatsHandler")

    // /stats — в группе знаем модель, в личке спрашиваем (если несколько авто)
    suspend fun handleStats(msg: TgMessage) {
        val chatId = msg.chat.id
        val isGroup = msg.chat.type == "group" || msg.chat.type == "supergroup"
        logger.debug { "<83e0c6f2> Stats requested chat=$chatId isGroup=$isGroup user=${msg.from?.id}" }

        if (isGroup) {
            val chat = ctx.chatRepo.findById(chatId)
            if (chat == null) {
                ctx.tg.sendMessage(chatId, "⚠️ Чат не настроен. Используй /setup.")
                return
            }
            showStats(chatId, chat.carModelId)
        } else {
            val userId = msg.from?.id ?: return
            val owners = ctx.ownerRepo.findAllByUser(userId)
            when {
                owners.isEmpty() -> ctx.tg.sendMessage(userId, "У тебя нет зарегистрированных авто.")
                owners.size == 1 -> showStats(userId, owners.first().carModelId)
                else -> {
                    val models = owners.mapNotNull { ctx.carModelRepo.findById(it.carModelId) }
                    val rows = models.map { listOf(telegram.InlineButton(it.name, callbackData = "stats_model:${it.id}")) }
                    ctx.tg.sendMessage(
                        chatId = userId,
                        text = "Выбери модель для статистики:",
                        markup = telegram.InlineKeyboard(rows),
                    )
                }
            }
        }
    }

    // Callback: пользователь выбрал модель в личке
    suspend fun onModelSelected(cb: TgCallbackQuery, carModelId: Long) {
        val userId = cb.from.id
        ctx.tg.answerCallbackQuery(cb.id)
        showStats(userId, carModelId, editMessageId = cb.message?.messageId)
    }

    // Callback: показать полный список городов
    suspend fun onFullCities(cb: TgCallbackQuery, carModelId: Long) {
        val userId = cb.from.id
        val cities = ctx.statsRepo.byCities(carModelId)
        val model = ctx.carModelRepo.findById(carModelId)
        val text = buildString {
            append("📄 Все города — <b>${model?.name ?: "?"}</b>:\n\n")
            cities.forEachIndexed { i, it ->
                append("${i + 1}. ${it.city} — ${it.count}\n")
            }
        }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.sendMessage(chatId = userId, text = text)
    }

    private suspend fun showStats(chatId: Long, carModelId: Long, editMessageId: Int? = null) {
        val model = ctx.carModelRepo.findById(carModelId)
        val total = ctx.ownerRepo.countByModel(carModelId)
        logger.info { "<1a7d4b90> Showing stats model=${model?.name} total=$total to chat=$chatId" }
        val cities = ctx.statsRepo.byCities(carModelId)
        val mods = ctx.statsRepo.byModifications(carModelId)

        val citiesText = cities.take(5).joinToString("\n") { "🏙 ${it.city} — ${it.count}" }
            .ifEmpty { "(нет данных)" }
        val modsText = mods.take(5).joinToString("\n") { m ->
            val pct = if (total > 0) (m.count * 100 / total) else 0
            "${m.modification} — ${m.count} (${pct}%)"
        }.ifEmpty { "(нет данных)" }
        val moreCities = if (cities.size > 5) "\n…ещё ${cities.size - 5} городов" else ""

        val text = buildString {
            append("📊 <b>${model?.name ?: "?"}</b> — $total владельцев\n\n")
            append("По городам:\n$citiesText$moreCities\n\n")
            append("По комплектациям:\n$modsText")
        }

        if (editMessageId != null) {
            ctx.tg.editMessageText(
                chatId = chatId,
                messageId = editMessageId,
                text = text,
                markup = if (cities.size > 5) Keyboards.statsFull(carModelId) else null,
            )
        } else {
            ctx.tg.sendMessage(
                chatId = chatId,
                text = text,
                markup = if (cities.size > 5) Keyboards.statsFull(carModelId) else null,
            )
        }
    }
}
