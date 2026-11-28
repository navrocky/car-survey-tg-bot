package telegram

import bot.BotContext
import bot.BotStep
import dev.shivathapaa.logger.api.LoggerFactory

class UpdateRouter(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("UpdateRouter")

    // Callback-действия над конкретной группой: chatId — первый параметр
    private val chatAdminActions = setOf(
        "admin_chat", "rollcall", "rollcall_restart", "endrollcall", "chat_lang",
        "mods_menu", "mod_action", "mod_add", "mod_rename", "mod_del", "stats_admin",
    )

    // Общие разделы админ-панели (города дополнительно проверяют суперадмина в хендлере)
    private val anyChatAdminActions = setOf(
        "admin_top", "admin_groups", "admin_models", "admin_model",
        "admin_model_add", "admin_model_rename", "admin_model_del",
    )

    suspend fun handle(update: TgUpdate) {
        val msg = update.message
        val cb  = update.callbackQuery
        when {
            msg?.migrateToChatId != null   -> migrateChat(oldId = msg.chat.id, newId = msg.migrateToChatId)
            msg?.migrateFromChatId != null -> migrateChat(oldId = msg.migrateFromChatId, newId = msg.chat.id)
            cb  != null                    -> handleCallback(cb)
            msg != null && msg.isGroup()   -> handleGroupMessage(msg, update.updateId)
            msg != null && msg.isPrivate() -> handlePrivateMessage(msg)
        }
    }

    // Telegram присылает оба служебных сообщения (в старую и в новую группу) — migrate идемпотентен
    private suspend fun migrateChat(oldId: Long, newId: Long) {
        if (ctx.chatRepo.migrate(oldId, newId)) {
            logger.info { "<5e2a9c17> Chat migrated to supergroup old=$oldId new=$newId" }
        }
    }

    private suspend fun handleGroupMessage(msg: TgMessage, updateId: Long) {
        msg.newChatMembers?.let { members ->
            if (members.any { it.id == ctx.botId }) {
                logger.info { "<1b8f4c96> Bot added to group chat=${msg.chat.id}" }
                ctx.setup.handleBotAdded(msg)
                return
            }
        }
        val cmd = msg.commandName() ?: return
        // Диагностика эфемерных команд: обычную команду видят все, и спрятать её бот не может.
        // text — как набрана сама команда (с @именем бота или без), помогает понять, откуда её отправили
        logger.info {
            "<7e2d5a31> Group command=/$cmd ephemeral=${msg.ephemeralMessageId != null} " +
                "updateId=$updateId date=${msg.date} chat=${msg.chat.id} thread=${msg.topicId()} user=${msg.from?.id} name=${msg.from?.mention} " +
                "lang=${msg.from?.languageCode} messageId=${msg.messageId} ephemeralId=${msg.ephemeralMessageId} " +
                "replyTo=${msg.replyToMessage?.messageId} " +
                "anonymousAdmin=${msg.isFromAnonymousAdmin()} text='${msg.text?.substringBefore(' ')}'"
        }
        when (cmd) {
            "setup"   -> ctx.setup.handleSetup(msg)
            "checkin" -> ctx.checkin.handleCheckin(msg)
            "stats"   -> ctx.stats.handleStats(msg)
            "who"     -> ctx.who.handleWho(msg)
            "city"    -> ctx.city.handleCity(msg)
        }
    }

    private suspend fun handlePrivateMessage(msg: TgMessage) {
        val cmd = msg.commandName()
        if (cmd != null) {
            logger.debug { "<3f9c0b68> Private command=/$cmd user=${msg.from?.id}" }
            when (cmd) {
                "start" -> ctx.survey.handleStart(msg)
                "me"    -> ctx.profile.handleMe(msg)
                "stats" -> ctx.stats.handleStats(msg)
                "admin" -> ctx.admin.handleAdmin(msg)
            }
        } else {
            logger.debug { "<d4a7e152> Private text user=${msg.from?.id} text=${msg.text?.take(40)}" }
            ctx.survey.handleText(msg)
        }
    }

    private suspend fun handleCallback(cb: TgCallbackQuery) {
        val data = cb.data ?: run { ctx.tg.answerCallbackQuery(cb.id); return }
        val parts = data.split(":")
        val action = parts[0]
        logger.debug { "<80b3f6c9> Callback action=$action user=${cb.from.id} data=$data" }

        fun long(i: Int) = parts.getOrNull(i)?.toLongOrNull() ?: 0L
        // id темы форума; 0 или отсутствует (старые кнопки) = General
        fun thread(i: Int) = parts.getOrNull(i)?.toIntOrNull()?.takeIf { it != 0 }

        // Права проверяем на каждое нажатие: кнопки в старых сообщениях живут и после снятия
        // админа, а callback_data можно подделать
        val allowed = when (action) {
            in chatAdminActions    -> ctx.isChatAdmin(long(1), cb.from.id)
            "chat_lang_set"        -> ctx.isChatAdmin(long(2), cb.from.id)
            in anyChatAdminActions -> ctx.isAnyChatAdmin(cb.from.id)
            else                   -> true
        }
        if (!allowed) {
            logger.info { "<f1a6b385> Callback rejected: not admin user=${cb.from.id} data=$data" }
            ctx.tg.answerCallbackQuery(cb.id, ctx.stringsFor(cb.from.languageCode).adminsOnly, showAlert = true)
            return
        }

        when (action) {
            // Survey / регистрация
            "mod"            -> {
                val step = ctx.state.get(cb.from.id)
                when (step) {
                    is BotStep.EditModification -> ctx.profile.onEditModSelected(cb, long(1))
                    else                        -> ctx.survey.onModSelected(cb, long(1))
                }
            }
            "mod_other"      -> {
                val step = ctx.state.get(cb.from.id)
                when (step) {
                    is BotStep.EditModification -> ctx.profile.onEditModOther(cb)
                    else                        -> ctx.survey.onModOther(cb)
                }
            }
            "city"           -> {
                val step = ctx.state.get(cb.from.id)
                when (step) {
                    is BotStep.EditCity, is BotStep.EditCityText -> ctx.profile.onEditCitySelected(cb, long(1))
                    else                                         -> ctx.survey.onCitySelected(cb, long(1))
                }
            }
            "city_manual"    -> {
                val step = ctx.state.get(cb.from.id)
                when (step) {
                    is BotStep.EditCity, is BotStep.EditCityText -> ctx.profile.onEditCityManual(cb)
                    else                                         -> ctx.survey.onCityManual(cb)
                }
            }
            "city_save"      -> {
                val step = ctx.state.get(cb.from.id)
                when (step) {
                    is BotStep.EditCityText -> ctx.profile.onEditCitySave(cb)
                    else                    -> ctx.survey.onSaveCityText(cb)
                }
            }

            // Регистрация — назад
            "reg_back_mod"   -> ctx.survey.onRegBackToMod(cb)

            // Profile
            "edit_mod"         -> ctx.profile.onEditMod(cb, long(1))
            "edit_mod_cancel"  -> ctx.profile.onEditModCancel(cb, long(1))
            "edit_city"        -> ctx.profile.onEditCity(cb, long(1))
            "edit_city_cancel" -> ctx.profile.onEditCityCancel(cb, long(1))
            "rm_car"           -> ctx.profile.onRemoveCar(cb, long(1))
            "rm_car_ok"        -> ctx.profile.onRemoveCarConfirm(cb, long(1))
            "rm_car_cancel"    -> ctx.profile.onRemoveCarCancel(cb, long(1))
            "me"               -> ctx.profile.handleMeForUser(cb.from.id, cb.id, cb.from.languageCode)

            // Setup
            "model_select"   -> ctx.setup.onModelSelected(cb, long(1), long(2), thread(3))
            "model_new"      -> ctx.setup.onNewModel(cb, long(1), thread(2))

            // Admin — верхний уровень
            "admin_top"      -> ctx.admin.onAdminTop(cb)
            "admin_groups"   -> ctx.admin.onMyGroups(cb)

            // Admin — модели авто
            "admin_models"        -> ctx.admin.onCarModelsMenu(cb)
            "admin_model"         -> ctx.admin.onCarModelActions(cb, long(1))
            "admin_model_add"     -> ctx.admin.onCarModelAdd(cb)
            "admin_model_rename"  -> ctx.admin.onCarModelRename(cb, long(1))
            "admin_model_del"     -> ctx.admin.onCarModelDel(cb, long(1))

            // Admin — группы и перекличка
            "admin_chat"          -> ctx.admin.onChatSelected(cb, long(1))
            "rollcall"            -> ctx.admin.onRollCall(cb, long(1))
            "rollcall_restart"    -> ctx.admin.onRollCallRestart(cb, long(1))
            "endrollcall"         -> ctx.admin.onEndRollCall(cb, long(1))

            // Admin — язык группы
            "chat_lang"           -> ctx.admin.onChatLang(cb, long(1))
            "chat_lang_set"       -> ctx.admin.onChatLangSet(cb, parts.getOrNull(1) ?: "en", long(2))

            // Admin — комплектации
            "mods_menu"      -> ctx.admin.onModsMenu(cb, long(1))
            "mod_action"     -> ctx.admin.onModAction(cb, long(1), long(2))
            "mod_add"        -> ctx.admin.onModAdd(cb, long(1))
            "mod_rename"     -> ctx.admin.onModRename(cb, long(1), long(2))
            "mod_del"        -> ctx.admin.onModDel(cb, long(1), long(2))

            // Admin — города (суперадмин)
            "admin_cities"       -> ctx.admin.onCitiesMenu(cb)
            "admin_city"         -> ctx.admin.onCityActions(cb, long(1))
            "admin_city_rename"  -> ctx.admin.onCityRename(cb, long(1))
            "admin_city_del"     -> ctx.admin.onCityDel(cb, long(1))

            // Участники по городам (права проверяет хендлер)
            "people_cities"   -> ctx.city.onCities(cb, long(1), long(2).toInt())
            "people"          -> ctx.city.onPeople(cb, long(1), long(2), long(3).toInt())

            // Stats
            "stats_model"     -> ctx.stats.onModelSelected(cb, long(1))
            // у старых кнопок второго параметра нет — это все города модели
            "stats_cities"    -> ctx.stats.onFullCities(cb, long(1), long(2).takeIf { it != 0L })
            "stats_chat"      -> ctx.stats.onChatStats(cb, long(1))
            "stats_inline"    -> {
                val owners = ctx.ownerRepo.findAllByUser(cb.from.id)
                if (owners.size == 1) ctx.stats.onModelSelected(cb, owners.first().carModelId)
                else ctx.tg.answerCallbackQuery(cb.id, ctx.stringsFor(cb.from.languageCode).chooseModelForStats)
            }
            "stats_admin"     -> ctx.stats.onChatStats(cb, long(1))

            "noop"  -> ctx.tg.answerCallbackQuery(cb.id)
            else    -> ctx.tg.answerCallbackQuery(cb.id)
        }
    }
}
