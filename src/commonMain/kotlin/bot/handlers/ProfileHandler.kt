package bot.handlers

import bot.BotContext
import bot.BotStep
import bot.Keyboards
import dev.shivathapaa.logger.api.LoggerFactory
import telegram.TgCallbackQuery
import telegram.TgMessage

class ProfileHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("ProfileHandler")

    // /me в личке
    suspend fun handleMe(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        logger.debug { "<e5c9b024> Profile requested user=$userId" }
        showProfile(userId)
    }

    // вызов из callback
    suspend fun handleMeForUser(userId: Long, callbackQueryId: String) {
        ctx.tg.answerCallbackQuery(callbackQueryId)
        logger.debug { "<18f7a3d5> Profile requested (callback) user=$userId" }
        showProfile(userId)
    }

    private suspend fun showProfile(userId: Long) {
        val owners = ctx.ownerRepo.findAllByUser(userId)
        if (owners.isEmpty()) {
            ctx.tg.sendMessage(
                chatId = userId,
                text = "У тебя нет зарегистрированных автомобилей.\n" +
                    "Зайди в чат авто-клуба и используй /checkin.",
            )
            return
        }
        val sb = StringBuilder("🚗 Твои автомобили:\n")
        for ((i, owner) in owners.withIndex()) {
            val model = ctx.carModelRepo.findById(owner.carModelId)
            val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
            val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
            sb.append("\n${i + 1}. <b>${model?.name ?: "?"}</b> — ${mod?.name ?: "не указано"}, ${city?.name ?: "не указан"}")
        }
        // Показываем кнопки для каждого авто
        for (owner in owners) {
            val model = ctx.carModelRepo.findById(owner.carModelId)
            val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
            val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
            ctx.tg.sendMessage(
                chatId = userId,
                text = "<b>${model?.name ?: "?"}</b>\n${mod?.name ?: "?"} · ${city?.name ?: "?"}",
                markup = Keyboards.ownerActions(owner.id),
            )
        }
    }

    // Callback: изменить комплектацию
    suspend fun onEditMod(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: return
        val mods = ctx.modRepo.findByModel(owner.carModelId)
        logger.debug { "<6b2e0c84> Edit modification initiated user=$userId ownerId=$ownerId" }
        ctx.state.set(userId, BotStep.EditModification(ownerId, owner.carModelId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "Выбери новую комплектацию:",
            markup = Keyboards.modifications(mods, backCallbackData = "edit_mod_cancel:$ownerId"),
        )
    }

    // Callback: изменить город
    suspend fun onEditCity(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: return
        ctx.state.set(userId, BotStep.EditCity(ownerId, owner.carModelId))
        val topCities = ctx.cityRepo.topByModel(owner.carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "Выбери или введи новый город:",
            markup = Keyboards.topCities(topCities, backCallbackData = "edit_city_cancel:$ownerId"),
        )
    }

    // Callback: отмена редактирования комплектации — вернуться к карточке авто
    suspend fun onEditModCancel(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        ctx.state.clear(userId)
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: return
        val model = ctx.carModelRepo.findById(owner.carModelId)
        val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
        val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "<b>${model?.name ?: "?"}</b>\n${mod?.name ?: "?"} · ${city?.name ?: "?"}",
            markup = Keyboards.ownerActions(ownerId),
        )
    }

    // Callback: отмена редактирования города — вернуться к карточке авто
    suspend fun onEditCityCancel(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        ctx.state.clear(userId)
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: return
        val model = ctx.carModelRepo.findById(owner.carModelId)
        val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
        val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "<b>${model?.name ?: "?"}</b>\n${mod?.name ?: "?"} · ${city?.name ?: "?"}",
            markup = Keyboards.ownerActions(ownerId),
        )
    }

    // Callback: пользователь выбрал "Другая комплектация" в режиме редактирования
    suspend fun onEditModOther(cb: TgCallbackQuery) {
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = cb.from.id,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи название комплектации:",
        )
        // Состояние EditModification остаётся — текстовый ввод обрабатывается в handleText
    }

    // Callback: выбрана новая комплектация при редактировании
    suspend fun onEditModSelected(cb: TgCallbackQuery, modificationId: Long) {
        val userId = cb.from.id
        val step = ctx.state.get(userId) as? BotStep.EditModification
            ?: run { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела."); return }
        ctx.ownerRepo.updateModification(step.ownerId, modificationId)
        ctx.state.clear(userId)
        val mod = ctx.modRepo.findById(modificationId)
        logger.info { "<9d4f7a12> Modification updated user=$userId ownerId=${step.ownerId} mod=${mod?.name}" }
        ctx.tg.answerCallbackQuery(cb.id, "✅ Комплектация обновлена")
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✅ Комплектация обновлена: <b>${mod?.name}</b>",
        )
    }

    // Callback: "Другой город" — переход к ручному вводу (или переспросить если уже вводим)
    suspend fun onEditCityManual(cb: TgCallbackQuery) {
        val userId = cb.from.id
        when (val step = ctx.state.get(userId)) {
            is BotStep.EditCity     -> ctx.state.set(userId, BotStep.EditCityText(step.ownerId, step.carModelId))
            is BotStep.EditCityText -> { /* уже в режиме ввода, просто переспрашиваем */ }
            else -> { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела."); return }
        }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи название города (начни писать — я покажу подсказки):",
        )
    }

    // Callback: сохранить введённый текст как город при редактировании
    suspend fun onEditCitySave(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val step = ctx.state.get(userId) as? BotStep.EditCityText
            ?: run { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела."); return }
        val cityName = cb.message?.text
            ?.substringAfterLast("«")?.substringBeforeLast("»")
            ?.trim() ?: return
        val cityId = ctx.cityRepo.upsert(cityName)
        ctx.ownerRepo.updateCity(step.ownerId, cityId)
        ctx.state.clear(userId)
        logger.info { "<e2c9f047> City updated via text user=$userId ownerId=${step.ownerId} city=$cityName" }
        ctx.tg.answerCallbackQuery(cb.id, "✅ Город обновлён")
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✅ Город обновлён: <b>$cityName</b>",
        )
    }

    // Callback: выбран город из списка (топ или результаты поиска) при редактировании
    suspend fun onEditCitySelected(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        // Принимаем EditCity (топ-список) и EditCityText (результаты autocomplete)
        val ownerId = when (val s = ctx.state.get(userId)) {
            is BotStep.EditCity     -> s.ownerId
            is BotStep.EditCityText -> s.ownerId
            else -> { ctx.tg.answerCallbackQuery(cb.id, "Сессия устарела."); return }
        }
        val city = ctx.cityRepo.findById(cityId) ?: return
        ctx.ownerRepo.updateCity(ownerId, cityId)
        ctx.state.clear(userId)
        logger.info { "<c3a8e560> City updated user=$userId ownerId=$ownerId city=${city.name}" }
        ctx.tg.answerCallbackQuery(cb.id, "✅ Город обновлён")
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✅ Город обновлён: <b>${city.name}</b>",
        )
    }

    // Callback: удалить авто — показать подтверждение
    suspend fun onRemoveCar(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: return
        val model = ctx.carModelRepo.findById(owner.carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "Удалить <b>${model?.name ?: "?"}</b> из профиля? Ты будешь убран из статистики.",
            markup = Keyboards.confirmDelete(ownerId),
        )
    }

    // Callback: подтверждение удаления
    suspend fun onRemoveCarConfirm(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        logger.info { "<5f1b9d47> Car removed user=$userId ownerId=$ownerId" }
        ctx.ownerRepo.delete(ownerId)
        ctx.state.clear(userId)
        ctx.tg.answerCallbackQuery(cb.id, "Удалено ✓")
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✅ Автомобиль удалён из профиля.",
        )
    }

    // Callback: отмена удаления
    suspend fun onRemoveCarCancel(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: return
        val model = ctx.carModelRepo.findById(owner.carModelId)
        val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
        val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "<b>${model?.name ?: "?"}</b>\n${mod?.name ?: "?"} · ${city?.name ?: "?"}",
            markup = Keyboards.ownerActions(ownerId),
        )
    }
}
