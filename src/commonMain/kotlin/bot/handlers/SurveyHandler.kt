package bot.handlers

import bot.BotContext
import bot.BotStep
import bot.Keyboards
import dev.shivathapaa.logger.api.LoggerFactory
import telegram.TgCallbackQuery
import telegram.TgMessage
import telegram.TgUser
import util.MAX_NAME_LENGTH
import util.normalizeName

class SurveyHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("SurveyHandler")

    suspend fun handleStart(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        val payload = msg.text?.removePrefix("/start ")?.trim()

        when {
            payload.isNullOrEmpty() || payload == "/start" -> {
                logger.debug { "<5c1e8a40> Start without payload user=$userId" }
                sendWelcome(msg)
            }
            payload.startsWith("checkin_") -> {
                val parts = payload.split("_")
                if (parts.size < 2) { sendWelcome(msg); return }
                val chatId = parts[1].toLongOrNull() ?: run { sendWelcome(msg); return }
                val senderId = parts.getOrNull(2)?.toLongOrNull()
                if (senderId != null) ctx.checkin.deleteIfPending(senderId, chatId)
                // В старых ссылках темы нет
                parts.getOrNull(3)?.toIntOrNull()?.let { thread ->
                    ctx.checkin.rememberTopic(userId, chatId, thread.takeIf { it != 0 })
                }
                logger.info { "<2a7d4f93> Checkin deep-link user=$userId chat=$chatId" }
                startCheckinFlow(msg, chatId)
            }
            payload.startsWith("stats_") -> {
                val chatId = payload.removePrefix("stats_").toLongOrNull() ?: run { sendWelcome(msg); return }
                ctx.stats.showChatStats(userId, chatId, ctx.stringsFor(msg.from.languageCode))
            }
            payload.startsWith("setup_") -> {
                // setup_<chatId>[_<threadId>]; chatId отрицательный, '-' в payload допустим
                val parts = payload.removePrefix("setup_").split("_")
                val chatId = parts[0].toLongOrNull() ?: run { sendWelcome(msg); return }
                val threadId = parts.getOrNull(1)?.toIntOrNull()
                logger.info { "<b6e0c318> Setup deep-link user=$userId chat=$chatId thread=$threadId" }
                ctx.setup.handleSetupStart(msg, chatId, threadId)
            }
            else -> {
                logger.debug { "<9f5a1d72> Unknown start payload='$payload' user=$userId" }
                sendWelcome(msg)
            }
        }
    }

    private suspend fun sendWelcome(msg: TgMessage) {
        val s = ctx.stringsFor(msg.from?.languageCode)
        ctx.tg.sendMessage(chatId = msg.from!!.id, text = s.welcome)
    }

    private suspend fun startCheckinFlow(msg: TgMessage, chatId: Long) {
        val userId = msg.from?.id ?: return
        val s = ctx.stringsFor(msg.from.languageCode)
        val chat = ctx.chatRepo.findById(chatId)
        if (chat == null) {
            logger.debug { "<4c8b2e06> Checkin flow: chat=$chatId not configured, user=$userId" }
            ctx.tg.sendMessage(userId, s.chatNotConfiguredPrivate)
            return
        }
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val modelName = model?.name ?: ""

        val existing = ctx.ownerRepo.findByUserAndModel(userId, chat.carModelId)
        if (existing != null) {
            logger.debug { "<e1f7c439> User=$userId already registered for model=${chat.carModelId}" }
            markCheckedIn(chatId, userId, existing.id)
            val mod = existing.modificationId?.let { ctx.modRepo.findById(it) }
            val city = existing.cityId?.let { ctx.cityRepo.findById(it) }
            ctx.tg.sendMessage(
                chatId = userId,
                text = s.alreadyRegistered(
                    chat.title?.takeIf { it.isNotBlank() } ?: ctx.chatDisplayTitle(chatId),
                    modelName, mod?.name ?: "—", city?.name ?: "—",
                ),
                markup = Keyboards.ownerActions(existing.id, s),
            )
            return
        }

        val mods = ctx.modRepo.findByModel(chat.carModelId)
        logger.info { "<0d3a9b65> Starting registration flow user=$userId model=${chat.carModelId} ($modelName)" }
        ctx.state.set(userId, BotStep.AwaitModification(chat.carModelId, chatId))
        ctx.tg.sendMessage(
            chatId = userId,
            text = s.step1SelectMod(msg.from.firstName, modelName),
            markup = if (mods.isNotEmpty()) Keyboards.modifications(mods, s)
            else telegram.InlineKeyboard(listOf(listOf(telegram.InlineButton(s.btnTypeManually, callbackData = "mod_other:0")))),
        )
    }

    // Callback: выбрана комплектация из списка
    suspend fun onModSelected(cb: TgCallbackQuery, modificationId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val step = ctx.state.get(userId)
        val (carModelId, sourceChatId) = when (step) {
            is BotStep.AwaitModification -> Pair(step.carModelId, step.sourceChatId)
            else -> { ctx.tg.answerCallbackQuery(cb.id, s.sessionExpiredCheckin); return }
        }
        val mod = ctx.modRepo.findById(modificationId) ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        logger.debug { "<78c4f201> Mod selected user=$userId modificationId=$modificationId (${mod.name})" }
        ctx.state.set(userId, BotStep.AwaitCity(carModelId, sourceChatId, modificationId))
        val topCities = ctx.cityRepo.topByModel(carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.step2SelectCity,
            markup = if (topCities.isNotEmpty()) Keyboards.topCities(topCities, s, backCallbackData = "reg_back_mod:0")
            else telegram.InlineKeyboard(listOf(
                listOf(telegram.InlineButton(s.btnTypeCity, callbackData = "city_manual:0")),
                listOf(telegram.InlineButton(s.btnBack, callbackData = "reg_back_mod:0")),
            )),
        )
    }

    // Callback: "Другая комплектация" → текстовый ввод
    suspend fun onModOther(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.typeModName,
        )
    }

    // Callback: выбран город из топ-списка или autocomplete
    suspend fun onCitySelected(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val step = when (val st = ctx.state.get(userId)) {
            is BotStep.AwaitCity     -> st
            is BotStep.AwaitCityText -> BotStep.AwaitCity(st.carModelId, st.sourceChatId, st.modificationId)
            else -> { ctx.tg.answerCallbackQuery(cb.id, s.sessionExpired); return }
        }
        val city = ctx.cityRepo.findById(cityId) ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        logger.debug { "<a9e5b387> City selected user=$userId cityId=$cityId (${city.name})" }
        ctx.tg.answerCallbackQuery(cb.id)
        completeRegistration(cb.message!!.messageId, cb.from, step.carModelId, step.sourceChatId, step.modificationId, city.id, city.name)
    }

    // Callback: ввести город вручную (или переспросить)
    suspend fun onCityManual(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        when (val step = ctx.state.get(userId)) {
            is BotStep.AwaitCity     -> ctx.state.set(userId, BotStep.AwaitCityText(step.carModelId, step.sourceChatId, step.modificationId))
            is BotStep.AwaitCityText -> { }
            else -> { ctx.tg.answerCallbackQuery(cb.id, s.sessionExpired); return }
        }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.typeCityName,
        )
    }

    // Callback: сохранить введённый текст как название города
    suspend fun onSaveCityText(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val step = ctx.state.get(userId) as? BotStep.AwaitCityText
            ?: run { ctx.tg.answerCallbackQuery(cb.id, s.sessionExpired); return }
        val cityName = cb.message?.text
            ?.substringAfterLast("«")?.substringBeforeLast("»")
            ?.trim() ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        ctx.tg.answerCallbackQuery(cb.id)
        val cityId = ctx.cityRepo.upsert(cityName)
        val storedName = ctx.cityRepo.findById(cityId)?.name ?: cityName
        completeRegistration(cb.message.messageId, cb.from, step.carModelId, step.sourceChatId, step.modificationId, cityId, storedName)
    }

    // Callback: назад к шагу 1 (выбор комплектации)
    suspend fun onRegBackToMod(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val (carModelId, sourceChatId) = when (val st = ctx.state.get(userId)) {
            is BotStep.AwaitCity     -> Pair(st.carModelId, st.sourceChatId)
            is BotStep.AwaitCityText -> Pair(st.carModelId, st.sourceChatId)
            else -> { ctx.tg.answerCallbackQuery(cb.id, s.sessionExpired); return }
        }
        ctx.state.set(userId, BotStep.AwaitModification(carModelId, sourceChatId))
        val mods = ctx.modRepo.findByModel(carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.step1Back,
            markup = if (mods.isNotEmpty()) Keyboards.modifications(mods, s)
            else telegram.InlineKeyboard(listOf(listOf(telegram.InlineButton(s.btnTypeManually, callbackData = "mod_other:0")))),
        )
    }

    // Текстовые сообщения в личке
    suspend fun handleText(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        val raw = msg.text?.trim() ?: return
        val s = ctx.stringsFor(msg.from.languageCode)
        val step = ctx.state.get(userId)
        // Названия комплектаций и городов нормализуем; при неверном вводе шаг не меняется
        val takesName = step is BotStep.AwaitModification || step is BotStep.EditModification ||
            step is BotStep.AwaitCityText || step is BotStep.EditCityText ||
            step is BotStep.AwaitNewModName || step is BotStep.AwaitRenameModification ||
            step is BotStep.AwaitRenameCity
        val name = normalizeName(raw)
        if (takesName && name == null) {
            ctx.tg.sendMessage(chatId = userId, text = s.invalidName(MAX_NAME_LENGTH))
            return
        }
        val text = name ?: raw
        when (step) {
            is BotStep.EditModification -> {
                ctx.state.clear(userId)
                val mod = ctx.modRepo.findOrInsert(step.carModelId, text)
                ctx.ownerRepo.updateModification(step.ownerId, mod.id)
                logger.info { "<f4a1d823> Modification updated via text user=$userId ownerId=${step.ownerId} mod=${mod.name}" }
                ctx.tg.sendMessage(chatId = userId, text = s.modUpdatedTo(mod.name))
            }
            is BotStep.AwaitModification -> {
                val modId = ctx.modRepo.findOrInsert(step.carModelId, text).id
                ctx.state.set(userId, BotStep.AwaitCity(step.carModelId, step.sourceChatId, modId))
                val topCities = ctx.cityRepo.topByModel(step.carModelId)
                ctx.tg.sendMessage(
                    chatId = userId,
                    text = s.step2SelectCity,
                    markup = if (topCities.isNotEmpty()) Keyboards.topCities(topCities, s, backCallbackData = "reg_back_mod:0")
                    else telegram.InlineKeyboard(listOf(
                        listOf(telegram.InlineButton(s.btnTypeCity, callbackData = "city_manual:0")),
                        listOf(telegram.InlineButton(s.btnBack, callbackData = "reg_back_mod:0")),
                    )),
                )
            }
            is BotStep.AwaitCityText, is BotStep.EditCityText -> {
                val matches = ctx.cityRepo.search(text)
                val keyboard = Keyboards.cities(matches, s, prefix = if (matches.isEmpty()) text else null)
                ctx.tg.sendMessage(
                    chatId = userId,
                    text = if (matches.isNotEmpty()) s.citiesFound else s.cityNotFound(text),
                    markup = keyboard,
                )
            }
            is BotStep.AwaitNewCarModel -> {
                ctx.state.clear(userId)
                ctx.setup.handleNewCarModelText(msg, step.targetChatId, step.threadId)
            }
            is BotStep.AwaitNewModName -> {
                ctx.state.clear(userId)
                ctx.admin.handleNewModNameText(msg, step.carModelId)
            }
            is BotStep.AwaitNewCarModelAdmin -> {
                ctx.state.clear(userId)
                ctx.admin.handleNewCarModelAdminText(msg)
            }
            is BotStep.AwaitRenameCarModel -> {
                ctx.state.clear(userId)
                ctx.admin.handleRenameCarModelText(msg, step.modelId)
            }
            is BotStep.AwaitRenameModification -> {
                ctx.state.clear(userId)
                ctx.admin.handleModRenameText(msg, step.modId)
            }
            is BotStep.AwaitRenameCity -> {
                ctx.state.clear(userId)
                ctx.admin.handleCityRenameText(msg, step.cityId)
            }
            else -> { }
        }
    }

    // Пользователь отметился в группе: учитываем его в статистике группы и в идущей перекличке
    private suspend fun markCheckedIn(chatId: Long, userId: Long, ownerId: Long) {
        // Чата уже может не быть (сменил id), а по чужой ссылке может прийти не участник группы.
        // Если Telegram не отвечает на вопрос об участии, считаем участником.
        if (ctx.chatRepo.findById(chatId) == null) return
        if (ctx.isInChat(chatId, userId) == false) {
            logger.info { "<d83a5f2c> Check-in not counted: user=$userId is not in chat=$chatId" }
            return
        }
        ctx.chatOwnerRepo.link(chatId, ownerId)
        ctx.rollCallRepo.findActive(chatId)?.let { ctx.rollCallRepo.addParticipant(it.id, userId) }
    }

    private suspend fun completeRegistration(
        editMessageId: Int,
        user: TgUser,
        carModelId: Long,
        sourceChatId: Long,
        modificationId: Long,
        cityId: Long,
        cityName: String,
    ) {
        val userId = user.id
        val sUser = ctx.stringsFor(user.languageCode)
        ctx.state.clear(userId)
        val model = ctx.carModelRepo.findById(carModelId)
        val mod = ctx.modRepo.findById(modificationId)
        logger.info { "<3d0c7f4e> Registration complete user=$userId model=${model?.name} mod=${mod?.name} city=$cityName" }

        val ownerId = ctx.ownerRepo.upsert(
            telegramId = userId,
            carModelId = carModelId,
            username = user.username,
            displayName = user.displayName,
            modificationId = modificationId,
            cityId = cityId,
        )

        markCheckedIn(sourceChatId, userId, ownerId)

        ctx.tg.editMessageText(
            chatId = userId,
            messageId = editMessageId,
            text = sUser.registered(model?.name ?: "?", mod?.name ?: "?", cityName),
            markup = Keyboards.registered(sUser),
        )

        // Уведомление в группу — на языке группы, в тему, откуда пришли
        val chat = ctx.chatRepo.findById(sourceChatId) ?: return
        val text = ctx.stringsFor(chat.lang)
            .newMemberRegistered(user.displayName, user.mention, mod?.name ?: "?", cityName)
        val threadId = ctx.checkin.replyTopic(userId, chat)
        runCatching { ctx.tg.sendMessage(chatId = chat.id, text = text, threadId = threadId) }
            .getOrElse { e ->
                if (threadId == null) throw e
                logger.warn(throwable = e) { "<a7c3e591> Cannot post to thread=$threadId chat=${chat.id}, falling back to General" }
                ctx.tg.sendMessage(chatId = chat.id, text = text)
            }
    }
}
