package bot.handlers

import bot.BotContext
import bot.BotStep
import bot.Keyboards
import dev.shivathapaa.logger.api.LoggerFactory
import telegram.TgCallbackQuery
import telegram.TgMessage

class SetupHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("SetupHandler")

    // /setup в группе → отправляем кнопку со ссылкой в личку
    suspend fun handleSetup(msg: TgMessage) {
        val chatId = msg.chat.id
        val userId = msg.from?.id ?: return
        logger.info { "<7f0d5b63> Setup initiated chat=$chatId user=$userId" }
        val url = "https://t.me/${ctx.config.botUsername}?start=setup_$chatId"
        ctx.tg.sendMessage(
            chatId = chatId,
            text = "⚙️ Настройка — перейди в личку для привязки модели авто:",
            markup = telegram.InlineKeyboard(
                listOf(listOf(telegram.InlineButton(text = "⚙️ Открыть настройку", url = url)))
            ),
        )
    }

    // /start setup_<chatId> в личке
    suspend fun handleSetupStart(msg: TgMessage, targetChatId: Long) {
        val userId = msg.from?.id ?: return
        val chat = ctx.chatRepo.findById(targetChatId)
        val models = ctx.carModelRepo.findAll()
        val chatTitle = chat?.let {
            val model = ctx.carModelRepo.findById(it.carModelId)
            "«${model?.name ?: "неизвестная модель"}»"
        } ?: "«чат $targetChatId»"

        val text = if (chat != null) {
            val modelName = ctx.carModelRepo.findById(chat.carModelId)?.name ?: "?"
            "⚙️ Чат сейчас привязан к <b>$modelName</b>.\nВыбери новую модель или добавь новую:"
        } else {
            "⚙️ Настройка чата $chatTitle\nВыбери модель автомобиля:"
        }
        ctx.tg.sendMessage(
            chatId = userId,
            text = text,
            markup = Keyboards.modelList(models, targetChatId),
        )
    }

    // Callback: выбрана существующая модель
    suspend fun onModelSelected(cb: TgCallbackQuery, modelId: Long, targetChatId: Long) {
        val userId = cb.from.id
        val model = ctx.carModelRepo.findById(modelId) ?: return
        val chat = ctx.chatRepo.findById(targetChatId)
        val title = chat?.title
        logger.info { "<2b8e4c91> Chat=$targetChatId linked to model=${model.name} by user=$userId" }
        ctx.chatRepo.upsert(targetChatId, title, modelId)
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✅ Чат привязан к <b>${model.name}</b>",
        )
        ctx.tg.sendMessage(chatId = targetChatId, text = "✅ Чат настроен — <b>${model.name}</b>")
    }

    // Callback: добавить новую модель
    suspend fun onNewModel(cb: TgCallbackQuery, targetChatId: Long) {
        val userId = cb.from.id
        ctx.state.set(userId, BotStep.AwaitNewCarModel(targetChatId))
        ctx.tg.answerCallbackQuery(cb.id)
        ctx.tg.editMessageText(
            chatId = userId,
            messageId = cb.message!!.messageId,
            text = "✏️ Введи название модели (например: <i>Haval H7</i>):",
        )
    }

    // Текстовый ввод названия новой модели
    suspend fun handleNewCarModelText(msg: TgMessage, targetChatId: Long) {
        val userId = msg.from?.id ?: return
        val name = msg.text?.trim() ?: return
        ctx.state.clear(userId)

        val existing = ctx.carModelRepo.findByName(name)
        val modelId = existing?.id ?: ctx.carModelRepo.insert(name)
        logger.info { "<a3d1f706> New car model '$name' (id=$modelId, existing=${existing != null}) linked to chat=$targetChatId by user=$userId" }
        val chat = ctx.chatRepo.findById(targetChatId)
        ctx.chatRepo.upsert(targetChatId, chat?.title, modelId)

        ctx.tg.sendMessage(
            chatId = userId,
            text = "✅ Модель <b>$name</b> добавлена и чат привязан.",
        )
        ctx.tg.sendMessage(chatId = targetChatId, text = "✅ Чат настроен — <b>$name</b>")
    }

    // Бот добавлен в группу
    suspend fun handleBotAdded(msg: TgMessage) {
        ctx.tg.sendMessage(
            chatId = msg.chat.id,
            text = """Привет! Я бот для переклички владельцев авто 🚗
Администратор, выполни /setup для привязки этого чата к модели.
После настройки участники смогут регистрироваться командой /checkin.""",
        )
    }
}
