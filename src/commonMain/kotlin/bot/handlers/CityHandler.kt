package bot.handlers

import bot.BotContext
import bot.Keyboards
import bot.Strings
import dev.shivathapaa.logger.api.LoggerFactory
import repo.Chat
import repo.CityWithCount
import repo.Owner
import telegram.Ephemeral
import telegram.InlineKeyboard
import telegram.TgCallbackQuery
import telegram.TgMessage
import telegram.isFromAnonymousAdmin
import telegram.isGroup
import telegram.topicId
import util.escapeHtml
import util.findByNameIgnoreCase
import util.normalizeName

// У Telegram ограничены длина сообщения (4096), число элементов разметки (100) и кнопок
private const val CITIES_PAGE = 40
private const val PEOPLE_PAGE = 30
private const val LISTED_NAME_LENGTH = 30

private val whitespace = Regex("\\s+")

// Участники группы по городам: /city и кнопка под статистикой. Список видит только спросивший
class CityHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("CityHandler")

    private data class View(val text: String, val markup: InlineKeyboard? = null)

    suspend fun handleCity(msg: TgMessage) {
        val chat = ctx.chatRepo.findById(msg.chat.id)
        if (chat == null) {
            val s = ctx.stringsFor(null)
            if (ctx.replyEphemeral(msg, s.chatNotConfiguredGroup)) return
            ctx.tg.sendMessage(chatId = msg.chat.id, text = s.chatNotConfiguredGroup, threadId = msg.topicId())
            return
        }
        val sender = msg.from ?: return
        val s = ctx.stringsFor(sender.languageCode ?: chat.lang)
        val argument = msg.text?.trim()?.split(whitespace, limit = 2)?.getOrNull(1)
        logger.debug { "<5e2b2163> City requested chat=${chat.id} user=${sender.id} city=$argument" }

        val cities = citiesOf(chat)
        // Анонимному админу ответ уходит в группу — без имён, только кнопки городов
        val view = if (argument == null || msg.isFromAnonymousAdmin()) {
            citiesView(chat, cities, page = 0, s)
        } else {
            val city = normalizeName(argument)?.let { name -> cities.findByNameIgnoreCase(name) { it.name } }
            if (city != null) peopleView(chat, city, page = 0, s)
            else citiesView(chat, cities, page = 0, s, header = s.peopleCityNotFound(argument.take(LISTED_NAME_LENGTH)))
        }
        ctx.privateReply.send(msg, chat, sender, view.text, view.markup)
    }

    suspend fun onCities(cb: TgCallbackQuery, chatId: Long, page: Int) {
        val chat = accessibleChat(cb, chatId) ?: return
        val s = ctx.stringsFor(cb.from.languageCode ?: chat.lang)
        respond(cb, citiesView(chat, citiesOf(chat), page, s), s)
    }

    suspend fun onPeople(cb: TgCallbackQuery, chatId: Long, cityId: Long, page: Int) {
        val chat = accessibleChat(cb, chatId) ?: return
        val s = ctx.stringsFor(cb.from.languageCode ?: chat.lang)
        val cities = citiesOf(chat)
        val city = cities.find { it.id == cityId }
        // Из города кнопки уже все удалились или переехали — предлагаем выбрать заново
        val view = if (city != null) peopleView(chat, city, page, s) else citiesView(chat, cities, 0, s)
        respond(cb, view, s)
    }

    // Кнопки живут в старых сообщениях, а callback_data можно подделать — права проверяем на каждое нажатие
    private suspend fun accessibleChat(cb: TgCallbackQuery, chatId: Long): Chat? {
        val chat = ctx.chatRepo.findById(chatId)
        if (chat != null && ctx.canViewChatStats(chat, cb.from.id)) return chat
        logger.info { "<4b824341> City list rejected chat=$chatId user=${cb.from.id}" }
        val s = ctx.stringsFor(cb.from.languageCode ?: chat?.lang)
        ctx.tg.answerCallbackQuery(cb.id, s.statsNoAccess, showAlert = true)
        return null
    }

    // Нажали в группе — показываем там же, но только нажавшему; иначе (и при неудаче) — в личку
    private suspend fun respond(cb: TgCallbackQuery, view: View, s: Strings) {
        val groupMessage = cb.message?.takeIf { it.isGroup() }
        val shownInGroup = groupMessage != null && runCatching {
            ctx.tg.sendMessage(
                chatId = groupMessage.chat.id,
                text = view.text,
                markup = view.markup,
                threadId = groupMessage.topicId(),
                ephemeral = Ephemeral(callbackQueryId = cb.id),
            )
        }.isSuccess
        val shown = shownInGroup || runCatching { ctx.tg.sendMessage(cb.from.id, view.text, view.markup) }.isSuccess
        if (shown) ctx.tg.answerCallbackQuery(cb.id)
        else ctx.tg.answerCallbackQuery(cb.id, s.openBotAlert, showAlert = true)
    }

    // Города участников этой группы, сначала самые многочисленные
    private suspend fun citiesOf(chat: Chat): List<CityWithCount> =
        ctx.cityRepo.topByModel(chat.carModelId, limit = Int.MAX_VALUE, chatId = chat.id)

    private fun citiesView(
        chat: Chat,
        cities: List<CityWithCount>,
        page: Int,
        s: Strings,
        header: String = s.peopleChooseCity,
    ): View {
        if (cities.isEmpty()) return View(s.peopleNoData)
        val pages = cities.chunked(CITIES_PAGE)
        val current = page.coerceIn(pages.indices)
        return View(header, Keyboards.peopleCities(chat.id, pages[current], current, pages.size))
    }

    private suspend fun peopleView(chat: Chat, city: CityWithCount, page: Int, s: Strings): View {
        val owners = ctx.ownerRepo.findByCity(chat.carModelId, city.id, chat.id)
        val mods = ctx.modRepo.findByModel(chat.carModelId).associate { it.id to it.name }
        val pages = owners.chunked(PEOPLE_PAGE).ifEmpty { listOf(emptyList()) }
        val current = page.coerceIn(pages.indices)
        val lines = pages[current].mapIndexed { i, owner ->
            "${current * PEOPLE_PAGE + i + 1}. ${person(owner)} — ${(mods[owner.modificationId] ?: "?").escapeHtml()}"
        }
        return View(
            text = s.peopleHeader(city.name, owners.size) + "\n\n" + lines.joinToString("\n"),
            markup = Keyboards.people(chat.id, city.id, current, pages.size, s),
        )
    }

    // Имя со ссылкой на профиль и @username (ссылка по id срабатывает не при всех настройках приватности)
    private fun person(owner: Owner): String {
        val username = owner.username?.takeIf { it.isNotBlank() }
        val name = owner.displayName?.takeIf { it.isNotBlank() }?.shortened() ?: username ?: "?"
        val link = "<a href=\"tg://user?id=${owner.telegramId}\">${name.escapeHtml()}</a>"
        return if (username != null) "$link (@$username)" else link
    }

    // Не разрезаем суррогатную пару (эмодзи в имени)
    private fun String.shortened(): String {
        if (length <= LISTED_NAME_LENGTH) return this
        val cut = take(LISTED_NAME_LENGTH)
        return (if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut) + "…"
    }
}
