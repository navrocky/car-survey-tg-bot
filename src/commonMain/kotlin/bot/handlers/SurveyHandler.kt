package bot.handlers

import bot.BotContext
import bot.BotStep
import bot.Keyboards
import dev.shivathapaa.logger.api.LoggerFactory
import telegram.TgCallbackQuery
import telegram.TgMessage

class SurveyHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("SurveyHandler")

    // /start в личке — разбираем deep-link payload
    suspend fun handleStart(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        val payload = msg.text?.removePrefix("/start ")?.trim()

        when {
            payload.isNullOrEmpty() || payload == "/start" -> {
                logger.debug { "<5c1e8a40> Start without payload user=$userId" }
                sendWelcome(msg)
            }
            payload.startsWith("checkin_") -> {
                // checkin_<chatId>_<senderId>
                val parts = payload.split("_")
                if (parts.size < 2) { sendWelcome(msg); return }
                val chatId = parts[1].toLongOrNull() ?: run { sendWelcome(msg); return }
                val senderId = parts.getOrNull(2)?.toLongOrNull()
                if (senderId != null) ctx.checkin.deleteIfPending(senderId)
                logger.info { "<2a7d4f93> Checkin deep-link user=$userId chat=$chatId" }
                startCheckinFlow(msg, chatId)
            }
            payload.startsWith("setup_") -> {
                val chatId = payload.removePrefix("setup_").toLongOrNull() ?: run { sendWelcome(msg); return }
                logger.info { "<b6e0c318> Setup deep-link user=$userId chat=$chatId" }
                ctx.setup.handleSetupStart(msg, chatId)
            }
            else -> {
                logger.debug { "<9f5a1d72> Unknown start payload='$payload' user=$userId" }
                sendWelcome(msg)
            }
        }
    }

    private suspend fun sendWelcome(msg: TgMessage) {
        ctx.tg.sendMessage(
            chatId = msg.from!!.id,
            text = """Привет! Я бот для переклички владельцев авто 🚗
Чтобы зарегистрироваться, перейди в чат своего авто-клуба и введи /checkin.""",
        )
    }

    private suspend fun startCheckinFlow(msg: TgMessage, chatId: Long) {
        val userId = msg.from?.id ?: return
        val chat = ctx.chatRepo.findById(chatId)
        if (chat == null) {
            logger.debug { "<4c8b2e06> Checkin flow: chat=$chatId not configured, user=$userId" }
            ctx.tg.sendMessage(userId, "⚠️ Чат не настроен. Обратись к администратору группы.")
            return
        }
        val model = ctx.carModelRepo.findById(chat.carModelId)
        val modelName = model?.name ?: "автомобиль"

        // Если уже зарегистрирован — показываем текущие данные
        val existing = ctx.ownerRepo.findByUserAndModel(userId, chat.carModelId)
        if (existing != null) {
            logger.debug { "<e1f7c439> User=$userId already registered for model=${chat.carModelId}" }
            val mod = existing.modificationId?.let { ctx.modRepo.findById(it) }
            val city = existing.cityId?.let { ctx.cityRepo.findById(it) }
            ctx.tg.sendMessage(
                chatId = userId,
                text = "✅ Ты уже зарегистрирован как владелец <b>$modelName</b>.\n" +
                    "Комплектация: <b>${mod?.name ?: "не указана"}</b>\n" +
                    "Город: <b>${city?.name ?: "не указан"}</b>",
                markup = Keyboards.ownerActions(existing.id),
            )
            return
        }

        val mods = ctx.modRepo.findByModel(chat.carModelId)
        logger.info { "<0d3a9b65> Starting registration flow user=$userId model=${chat.carModelId} (${modelName})" }
        ctx.state.set(userId, BotStep.AwaitModification(chat.carModelId, chatId))
        ctx.tg.sendMessage(
            chatId = userId,
            text = "Привет, ${msg.from.firstName}! 👋 Регистрирую тебя как владельца <b>$modelName</b>.\n\n" +
                "Шаг 1/2 — Выбери комплектацию:",
            markup = if (mods.isNotEmpty()) Keyboards.modifications(mods) else telegram.InlineKeyboard(
                listOf(listOf(telegram.InlineButton("✏️ Ввести вручную", callbackData = "mod_other:0")))
            ),
        )
    }

    // Callback: выбрана комплектация из списка
    suspend fun onModSelected(cb: TgCallbackQuery, modificationId: Long) {
        val userId = cb.from.id
        val step = ctx.state.get(userId)
        val (carModelId, sourceChatId) = when (step) {
            is BotStep.AwaitModification -> Pair(step.carModelId, step.sourceChatId)
            else -> { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела, введи /checkin снова."); return }
        }
        val mod = ctx.modRepo.findById(modificationId) ?: return
        logger.debug { "<78c4f201> Mod selected user=$userId modificationId=$modificationId (${mod.name})" }
        ctx.state.set(userId, BotStep.AwaitCity(carModelId, sourceChatId, modificationId))
        val topCities = ctx.cityRepo.topByModel(carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "Шаг 2/2 — Из какого ты города?",
            markup = if (topCities.isNotEmpty()) Keyboards.topCities(topCities, backCallbackData = "reg_back_mod:0")
            else telegram.InlineKeyboard(listOf(
                listOf(telegram.InlineButton("✏️ Ввести город", callbackData = "city_manual:0")),
                listOf(telegram.InlineButton("⬅️ Назад", callbackData = "reg_back_mod:0")),
            )),
        )
    }

    // Callback: пользователь выбрал "Другая комплектация" → переходит в текстовый ввод
    suspend fun onModOther(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val step = ctx.state.get(userId) as? BotStep.AwaitModification
            ?: run { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела."); return }
        // Остаём в шаге AwaitModification, но ждём текстового ввода
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи название комплектации (например: <i>2.0T 4WD Elite</i>):",
        )
    }

    // Callback: выбран город из списка (из topCities или из autocomplete)
    suspend fun onCitySelected(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        // Город можно выбрать как из AwaitCity (список топ-городов), так и из AwaitCityText (результаты поиска)
        val step = when (val s = ctx.state.get(userId)) {
            is BotStep.AwaitCity     -> s
            is BotStep.AwaitCityText -> BotStep.AwaitCity(s.carModelId, s.sourceChatId, s.modificationId)
            else -> { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела."); return }
        }
        val city = ctx.cityRepo.findById(cityId) ?: return
        logger.debug { "<a9e5b387> City selected user=$userId cityId=$cityId (${city.name})" }
        ctx.tg.answerCallbackQuery(cb.id)
        completeRegistration(cb.message!!.messageId, cb.from, step.carModelId, step.sourceChatId, step.modificationId, city.id, city.name)
    }

    // Callback: ввести город вручную (или переспросить если уже в режиме ввода)
    suspend fun onCityManual(cb: TgCallbackQuery) {
        val userId = cb.from.id
        when (val step = ctx.state.get(userId)) {
            is BotStep.AwaitCity     -> ctx.state.set(userId, BotStep.AwaitCityText(step.carModelId, step.sourceChatId, step.modificationId))
            is BotStep.AwaitCityText -> { /* уже в режиме ввода, просто переспрашиваем */ }
            else -> { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела."); return }
        }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи название города (начни писать — я покажу подсказки):",
        )
    }

    // Callback: сохранить введённый текст как название города
    suspend fun onSaveCityText(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val step = ctx.state.get(userId) as? BotStep.AwaitCityText
            ?: run { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела."); return }
        // Данные текущего ввода хранятся в тексте кнопки — берём из последнего сообщения
        val cityName = cb.message?.text
            ?.substringAfterLast("«")?.substringBeforeLast("»")
            ?.trim() ?: return
        ctx.tg.answerCallbackQuery(cb.id)
        val cityId = ctx.cityRepo.upsert(cityName)
        completeRegistration(cb.message.messageId, cb.from, step.carModelId, step.sourceChatId, step.modificationId, cityId, cityName)
    }

    // Текстовые сообщения в личке — обработка по текущему шагу
    suspend fun handleText(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        val text = msg.text?.trim() ?: return
        when (val step = ctx.state.get(userId)) {
            is BotStep.EditModification -> {
                // Пользователь ввёл название комплектации вручную в режиме редактирования профиля
                ctx.state.clear(userId)
                val modId = ctx.modRepo.insert(step.carModelId, text)
                ctx.ownerRepo.updateModification(step.ownerId, modId)
                logger.info { "<f4a1d823> Modification updated via text user=$userId ownerId=${step.ownerId} mod=$text" }
                ctx.tg.sendMessage(chatId = userId, text = "✅ Комплектация обновлена: <b>$text</b>.")
            }
            is BotStep.AwaitModification -> {
                // Пользователь ввёл название комплектации вручную
                val modId = ctx.modRepo.insert(step.carModelId, text)
                ctx.state.set(userId, BotStep.AwaitCity(step.carModelId, step.sourceChatId, modId))
                val topCities = ctx.cityRepo.topByModel(step.carModelId)
                ctx.tg.sendMessage(
                    chatId = userId,
                    text = "Шаг 2/2 — Из какого ты города?",
                    markup = if (topCities.isNotEmpty()) Keyboards.topCities(topCities, backCallbackData = "reg_back_mod:0")
                    else telegram.InlineKeyboard(listOf(
                        listOf(telegram.InlineButton("✏️ Ввести город", callbackData = "city_manual:0")),
                        listOf(telegram.InlineButton("⬅️ Назад", callbackData = "reg_back_mod:0")),
                    )),
                )
            }
            is BotStep.AwaitCityText, is BotStep.EditCityText -> {
                // Автокомплит: ищем города по префиксу
                val matches = ctx.cityRepo.search(text)
                val keyboard = Keyboards.cities(matches, prefix = if (matches.isEmpty()) text else null)
                ctx.tg.sendMessage(
                    chatId = userId,
                    text = if (matches.isNotEmpty()) "Подходящие города:" else "Город не найден. Сохранить «$text»?",
                    markup = keyboard,
                )
            }
            is BotStep.AwaitNewCarModel -> {
                ctx.state.clear(userId)
                ctx.setup.handleNewCarModelText(msg, step.targetChatId)
            }
            is BotStep.AwaitNewModName -> {
                ctx.state.clear(userId)
                ctx.admin.handleNewModNameText(msg, step.carModelId, step.targetChatId)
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
                ctx.admin.handleModRenameText(msg, step.modId, step.carModelId, step.chatId)
            }
            is BotStep.AwaitRenameCity -> {
                ctx.state.clear(userId)
                ctx.admin.handleCityRenameText(msg, step.cityId)
            }
            else -> { /* игнорируем */ }
        }
    }

    private suspend fun completeRegistration(
        editMessageId: Int,
        user: telegram.TgUser,
        carModelId: Long,
        sourceChatId: Long,
        modificationId: Long,
        cityId: Long,
        cityName: String,
    ) {
        val userId = user.id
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

        ctx.tg.editMessageText(
            chatId = userId,
            messageId = editMessageId,
            text = "✅ Зарегистрирован!\n" +
                "<b>${model?.name}</b> — ${mod?.name ?: "?"}, $cityName",
            markup = Keyboards.registered(model?.name ?: ""),
        )

        // Уведомление в исходную группу
        ctx.tg.sendMessage(
            chatId = sourceChatId,
            text = "🚗 ${user.displayName} (${user.mention}) зарегистрировался: ${mod?.name ?: "?"}, $cityName",
        )
    }

    // Callback: вернуться к выбору комплектации (шаг 1) с шага 2
    suspend fun onRegBackToMod(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val (carModelId, sourceChatId) = when (val s = ctx.state.get(userId)) {
            is BotStep.AwaitCity     -> Pair(s.carModelId, s.sourceChatId)
            is BotStep.AwaitCityText -> Pair(s.carModelId, s.sourceChatId)
            else -> { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела."); return }
        }
        ctx.state.set(userId, BotStep.AwaitModification(carModelId, sourceChatId))
        val mods = ctx.modRepo.findByModel(carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "Шаг 1/2 — Выбери комплектацию:",
            markup = if (mods.isNotEmpty()) Keyboards.modifications(mods)
            else telegram.InlineKeyboard(listOf(
                listOf(telegram.InlineButton("✏️ Ввести вручную", callbackData = "mod_other:0")),
            )),
        )
    }
}
