package bot.handlers

import bot.BotContext
import bot.BotStep
import bot.Keyboards
import dev.shivathapaa.logger.api.LoggerFactory
import telegram.TgCallbackQuery
import telegram.TgMessage
import util.escapeHtml

class ProfileHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("ProfileHandler")

    suspend fun handleMe(msg: TgMessage) {
        val userId = msg.from?.id ?: return
        logger.debug { "<e5c9b024> Profile requested user=$userId" }
        showProfile(userId, msg.from.languageCode)
    }

    suspend fun handleMeForUser(userId: Long, callbackQueryId: String, languageCode: String?) {
        ctx.tg.answerCallbackQuery(callbackQueryId)
        logger.debug { "<18f7a3d5> Profile requested (callback) user=$userId" }
        showProfile(userId, languageCode)
    }

    private suspend fun showProfile(userId: Long, languageCode: String?) {
        val s = ctx.stringsFor(languageCode)
        val owners = ctx.ownerRepo.findAllByUser(userId)
        if (owners.isEmpty()) {
            ctx.tg.sendMessage(chatId = userId, text = s.noCarsRegistered)
            return
        }
        val sb = StringBuilder(s.myCarsHeader)
        for ((i, owner) in owners.withIndex()) {
            val model = ctx.carModelRepo.findById(owner.carModelId)
            val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
            val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
            sb.append("\n${i + 1}. <b>${html(model?.name)}</b> — ${html(mod?.name)}, ${html(city?.name)}")
        }
        for (owner in owners) {
            val model = ctx.carModelRepo.findById(owner.carModelId)
            val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
            val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
            ctx.tg.sendMessage(
                chatId = userId,
                text = carCard(model?.name, mod?.name, city?.name),
                markup = Keyboards.ownerActions(owner.id, s),
            )
        }
    }

    private fun html(name: String?) = (name ?: "?").escapeHtml()

    private fun carCard(model: String?, mod: String?, city: String?) =
        "<b>${html(model)}</b>\n${html(mod)} · ${html(city)}"

    suspend fun onEditMod(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        val mods = ctx.modRepo.findByModel(owner.carModelId)
        logger.debug { "<6b2e0c84> Edit modification initiated user=$userId ownerId=$ownerId" }
        ctx.state.set(userId, BotStep.EditModification(ownerId, owner.carModelId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.selectNewMod,
            markup = Keyboards.modifications(mods, s, backCallbackData = "edit_mod_cancel:$ownerId"),
        )
    }

    suspend fun onEditCity(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        ctx.state.set(userId, BotStep.EditCity(ownerId, owner.carModelId))
        val topCities = ctx.cityRepo.topByModel(owner.carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.selectOrTypeCity,
            markup = Keyboards.topCities(topCities, s, backCallbackData = "edit_city_cancel:$ownerId"),
        )
    }

    suspend fun onEditModCancel(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.state.clear(userId)
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        val model = ctx.carModelRepo.findById(owner.carModelId)
        val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
        val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = carCard(model?.name, mod?.name, city?.name),
            markup = Keyboards.ownerActions(ownerId, s),
        )
    }

    suspend fun onEditCityCancel(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.state.clear(userId)
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        val model = ctx.carModelRepo.findById(owner.carModelId)
        val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
        val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = carCard(model?.name, mod?.name, city?.name),
            markup = Keyboards.ownerActions(ownerId, s),
        )
    }

    suspend fun onEditModOther(cb: TgCallbackQuery) {
        val s = ctx.stringsFor(cb.from.languageCode)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = cb.from.id,
            messageId = cb.message!!.messageId,
            text = s.typeModName,
        )
    }

    suspend fun onEditModSelected(cb: TgCallbackQuery, modificationId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val step = ctx.state.get(userId) as? BotStep.EditModification
            ?: run { ctx.tg.answerCallbackQuery(cb.id, s.sessionExpired); return }
        ctx.ownerRepo.updateModification(step.ownerId, modificationId)
        ctx.state.clear(userId)
        val mod = ctx.modRepo.findById(modificationId)
        logger.info { "<9d4f7a12> Modification updated user=$userId ownerId=${step.ownerId} mod=${mod?.name}" }
        ctx.tg.answerCallbackQuery(cb.id, s.modUpdated)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.modUpdatedTo(mod?.name ?: "?"),
        )
    }

    suspend fun onEditCityManual(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        when (val step = ctx.state.get(userId)) {
            is BotStep.EditCity     -> ctx.state.set(userId, BotStep.EditCityText(step.ownerId, step.carModelId))
            is BotStep.EditCityText -> { }
            else -> { ctx.tg.answerCallbackQuery(cb.id, s.sessionExpired); return }
        }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.typeCityName,
        )
    }

    suspend fun onEditCitySave(cb: TgCallbackQuery) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val step = ctx.state.get(userId) as? BotStep.EditCityText
            ?: run { ctx.tg.answerCallbackQuery(cb.id, s.sessionExpired); return }
        val cityName = cb.message?.text
            ?.substringAfterLast("«")?.substringBeforeLast("»")
            ?.trim() ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        val cityId = ctx.cityRepo.upsert(cityName)
        val storedName = ctx.cityRepo.findById(cityId)?.name ?: cityName
        ctx.ownerRepo.updateCity(step.ownerId, cityId)
        ctx.state.clear(userId)
        logger.info { "<e2c9f047> City updated via text user=$userId ownerId=${step.ownerId} city=$cityName" }
        ctx.tg.answerCallbackQuery(cb.id, s.cityUpdated)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message.messageId,
            text = s.cityUpdatedTo(storedName),
        )
    }

    suspend fun onEditCitySelected(cb: TgCallbackQuery, cityId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val ownerId = when (val st = ctx.state.get(userId)) {
            is BotStep.EditCity     -> st.ownerId
            is BotStep.EditCityText -> st.ownerId
            else -> { ctx.tg.answerCallbackQuery(cb.id, s.sessionExpired); return }
        }
        val city = ctx.cityRepo.findById(cityId) ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        ctx.ownerRepo.updateCity(ownerId, cityId)
        ctx.state.clear(userId)
        logger.info { "<c3a8e560> City updated user=$userId ownerId=$ownerId city=${city.name}" }
        ctx.tg.answerCallbackQuery(cb.id, s.cityUpdated)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.cityUpdatedTo(city.name),
        )
    }

    suspend fun onRemoveCar(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        val model = ctx.carModelRepo.findById(owner.carModelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.deleteCarConfirm(model?.name ?: "?"),
            markup = Keyboards.confirmDelete(ownerId, s),
        )
    }

    suspend fun onRemoveCarConfirm(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        if (ctx.ownerRepo.findAllByUser(userId).none { it.id == ownerId }) {
            ctx.tg.answerCallbackQuery(cb.id)
            return
        }
        logger.info { "<5f1b9d47> Car removed user=$userId ownerId=$ownerId" }
        ctx.chatOwnerRepo.unlinkOwner(ownerId)
        ctx.ownerRepo.delete(ownerId)
        ctx.state.clear(userId)
        ctx.tg.answerCallbackQuery(cb.id, s.deleted)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = s.carDeleted,
        )
    }

    suspend fun onRemoveCarCancel(cb: TgCallbackQuery, ownerId: Long) {
        val userId = cb.from.id
        val s = ctx.stringsFor(cb.from.languageCode)
        val owner = ctx.ownerRepo.findAllByUser(userId).find { it.id == ownerId } ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        val model = ctx.carModelRepo.findById(owner.carModelId)
        val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }
        val city = owner.cityId?.let { ctx.cityRepo.findById(it) }
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = carCard(model?.name, mod?.name, city?.name),
            markup = Keyboards.ownerActions(ownerId, s),
        )
    }
}
