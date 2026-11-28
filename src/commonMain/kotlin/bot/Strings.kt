package bot

import util.escapeHtml

interface Strings {

    // ── Кнопки ──────────────────────────────────────────────────────────────

    val btnBack: String
    val btnOtherMod: String
    val btnOtherCity: String
    fun btnSaveCity(prefix: String): String
    val btnRegister: String
    val btnOpenSetup: String
    val btnRollCallStart: String
    val btnRollCallEnd: String
    val btnMods: String
    val btnStats: String
    val btnMyGroups: String
    val btnCarModels: String
    val btnCities: String
    val btnAdd: String
    val btnRename: String
    val btnDelete: String
    val btnLockedSuperadmin: String
    val btnAddModel: String
    val btnAllCities: String
    val btnChange: String
    val btnYesDelete: String
    val btnCancel: String
    val btnEditMod: String
    val btnEditCity: String
    val btnTypeManually: String
    val btnTypeCity: String
    val btnLang: String
    val btnLangRu: String
    val btnLangEn: String
    val btnRestartRollCall: String

    // ── SurveyHandler ────────────────────────────────────────────────────────

    val welcome: String
    val chatNotConfiguredPrivate: String
    fun alreadyRegistered(chatTitle: String, model: String, mod: String, city: String): String
    fun step1SelectMod(firstName: String, model: String): String
    val step1Back: String
    val step2SelectCity: String
    val citiesFound: String
    fun cityNotFound(text: String): String
    fun registered(model: String, mod: String, city: String): String
    fun newMemberRegistered(displayName: String, mention: String, mod: String, city: String): String
    val sessionExpired: String
    val sessionExpiredCheckin: String
    fun invalidName(maxLength: Int): String

    // ── CheckinHandler ───────────────────────────────────────────────────────

    val chatNotConfiguredGroup: String
    fun checkinPrompt(mention: String, model: String): String

    // ── SetupHandler ─────────────────────────────────────────────────────────

    val setupOpenPrivatePrompt: String
    val setupOpenPrivateBtn: String
    fun setupCurrentModel(model: String): String
    fun setupSelectModel(chatTitle: String): String
    val setupTypeModelName: String
    fun setupLinkedPrivate(model: String): String
    fun setupLinkedGroup(model: String): String
    fun setupModelAdded(name: String): String
    val botAddedWelcome: String
    val setupAdminsOnly: String
    val cmdSetup: String
    val cmdCheckin: String
    val cmdStats: String
    val cmdMe: String
    val cmdAdmin: String

    // ── ProfileHandler ───────────────────────────────────────────────────────

    val noCarsRegistered: String
    val myCarsHeader: String
    val selectNewMod: String
    val selectOrTypeCity: String
    val typeModName: String
    val typeCityName: String
    val modUpdated: String
    fun modUpdatedTo(name: String): String
    val cityUpdated: String
    fun cityUpdatedTo(name: String): String
    fun deleteCarConfirm(model: String): String
    val carDeleted: String

    // ── AdminHandler — группа ─────────────────────────────────────────────────

    fun rollCallMessage(model: String): String
    val rollCallEndedShort: String
    fun rollCallEndedWithCount(count: Long): String
    fun chatConfiguredGroup(model: String): String

    // ── AdminHandler — личка ──────────────────────────────────────────────────

    val adminPanel: String
    val adminsOnly: String
    val noAdminChats: String
    val chooseGroup: String
    fun chatInfo(title: String, model: String, rollCallActive: Boolean): String
    val rollCallAlreadyActive: String
    val confirmRestartRollCall: String
    fun rollCallStarted(pinned: Boolean): String
    val noActiveRollCall: String
    val rollCallEndedPrivate: String
    val chatNotFound: String
    val deleted: String
    fun modsHeader(model: String): String
    val modNotFound: String
    fun modInfo(name: String, owners: Long): String
    val typeNewModName: String
    fun typeRenameModName(name: String): String
    val modLockedSuperadmin: String
    val modDeletedSuperadminOnly: String
    fun modRenamed(name: String): String
    fun modAdded(name: String, model: String): String
    fun modAlreadyExists(name: String): String
    fun modelsHeader(count: Int): String
    val modelNotFound: String
    fun modelInfo(name: String, chats: Int, owners: Long): String
    val typeNewModelName: String
    fun typeRenameModelName(name: String): String
    val modelLockedSuperadmin: String
    fun modelInUseCannotDelete(chats: Int, owners: Long): String
    fun modelAlreadyExists(name: String): String
    fun modelAdded(name: String): String
    fun modelRenamed(name: String): String
    val superadminOnly: String
    fun citiesHeader(count: Int): String
    val cityNotFound: String
    fun cityInfo(name: String, owners: Long): String
    fun typeRenameCityName(name: String): String
    fun cityAlreadyExists(name: String): String
    fun cityRenamed(name: String): String
    fun cityDeleted(checkins: Long): String
    fun langCurrent(lang: String): String
    fun langChanged(lang: String): String

    // ── WhoHandler ───────────────────────────────────────────────────────────

    val cmdWho: String
    fun whoInfo(name: String, model: String, mod: String, city: String): String
    fun whoNotRegistered(name: String, model: String): String
    val whoUsage: String
    val whoUnknownUser: String

    // ── CityHandler ──────────────────────────────────────────────────────────

    val cmdCity: String
    val btnCity: String
    val peopleChooseCity: String
    fun peopleHeader(city: String, count: Int): String
    val peopleNoData: String
    fun peopleCityNotFound(city: String): String
    val openBotAlert: String

    // ── PrivateReply ─────────────────────────────────────────────────────────

    fun openBotPrompt(mention: String, command: String): String
    val btnOpenBot: String

    // ── StatsHandler ─────────────────────────────────────────────────────────

    val noCarsForStats: String
    val chooseModelForStats: String
    fun statsMessage(model: String, total: Long, cities: String, mods: String): String
    val noData: String
    fun moreCity(count: Int): String
    fun allCitiesHeader(model: String): String
    val chatNotConfiguredStats: String
    fun statsPair(model: String, local: String, global: String): String
    fun statsLocalHeader(chatTitle: String, total: Long): String
    fun statsGlobalHeader(total: Long): String
    fun statsSection(header: String, cities: String, mods: String): String
    val btnAllGroupCities: String
    fun btnGroupStats(chatTitle: String): String
    fun statsOpenPrivatePrompt(mention: String): String
    val btnOpenStats: String
    val statsNoAccess: String
}

// ─── Русский ──────────────────────────────────────────────────────────────────

object RuStrings : Strings {

    override val btnBack = "⬅️ Назад"
    override val btnOtherMod = "✏️ Другая"
    override val btnOtherCity = "✏️ Другой город"
    override fun btnSaveCity(prefix: String) = "💾 Сохранить «$prefix»"
    override val btnRegister = "🚗 Зарегистрироваться"
    override val btnOpenSetup = "⚙️ Открыть настройку"
    override val btnRollCallStart = "📋 Перекличку"
    override val btnRollCallEnd = "⏹ Завершить"
    override val btnMods = "⚙️ Комплектации"
    override val btnStats = "📊 Статистика"
    override val btnMyGroups = "🚗 Мои группы"
    override val btnCarModels = "📋 Модели авто"
    override val btnCities = "🏙 Города"
    override val btnAdd = "➕ Добавить"
    override val btnRename = "✏️ Переименовать"
    override val btnDelete = "🗑 Удалить"
    override val btnLockedSuperadmin = "🔒 Используется — только суперадмин"
    override val btnAddModel = "➕ Добавить модель"
    override val btnAllCities = "📄 Все города"
    override val btnChange = "✏️ Изменить"
    override val btnYesDelete = "✅ Да, удалить"
    override val btnCancel = "❌ Отмена"
    override val btnEditMod = "✏️ Комплектация"
    override val btnEditCity = "✏️ Город"
    override val btnTypeManually = "✏️ Ввести вручную"
    override val btnTypeCity = "✏️ Ввести город"
    override val btnLang = "🌐 Язык"
    override val btnLangRu = "🇷🇺 Русский"
    override val btnLangEn = "🇬🇧 English"
    override val btnRestartRollCall = "✅ Завершить и начать"

    override val welcome = "Привет! Я бот для переклички владельцев авто 🚗\nЧтобы зарегистрироваться, перейди в чат своего авто-клуба и введи /checkin."
    override val chatNotConfiguredPrivate = "⚠️ Чат не настроен. Обратись к администратору группы."
    override fun alreadyRegistered(chatTitle: String, model: String, mod: String, city: String) =
        "✅ Ты учтён в группе <b>${chatTitle.escapeHtml()}</b>.\n" +
        "Ты уже зарегистрирован как владелец <b>${model.escapeHtml()}</b>.\nКомплектация: <b>${mod.escapeHtml()}</b>\nГород: <b>${city.escapeHtml()}</b>"
    override fun step1SelectMod(firstName: String, model: String) =
        "Привет, ${firstName.escapeHtml()}! 👋 Регистрирую тебя как владельца <b>${model.escapeHtml()}</b>.\n\nШаг 1/2 — Выбери комплектацию:"
    override val step1Back = "Шаг 1/2 — Выбери комплектацию:"
    override val step2SelectCity = "Шаг 2/2 — Из какого ты города?"
    override val citiesFound = "Подходящие города:"
    override fun cityNotFound(text: String) = "Город не найден. Сохранить «${text.escapeHtml()}»?"
    override fun registered(model: String, mod: String, city: String) =
        "✅ Зарегистрирован!\n<b>${model.escapeHtml()}</b> — ${mod.escapeHtml()}, ${city.escapeHtml()}"
    override fun newMemberRegistered(displayName: String, mention: String, mod: String, city: String) =
        "🚗 ${displayName.escapeHtml()} (${mention.escapeHtml()}) зарегистрировался: ${mod.escapeHtml()}, ${city.escapeHtml()}"
    override val sessionExpired = "Сессия устарела."
    override val sessionExpiredCheckin = "Сессия устарела, введи /checkin снова."
    override fun invalidName(maxLength: Int) = "⚠️ Название должно быть от 1 до $maxLength символов. Введи ещё раз."

    override val chatNotConfiguredGroup = "⚠️ Чат не настроен. Администратор должен выполнить /setup."
    override fun checkinPrompt(mention: String, model: String) = "${mention.escapeHtml()}, зарегистрируй свой <b>${model.escapeHtml()}</b>:"

    override val setupOpenPrivatePrompt = "⚙️ Настройка — перейди в личку для привязки модели авто:"
    override val setupOpenPrivateBtn = "⚙️ Открыть настройку"
    override fun setupCurrentModel(model: String) =
        "⚙️ Чат сейчас привязан к <b>${model.escapeHtml()}</b>.\nВыбери новую модель или добавь новую:"
    override fun setupSelectModel(chatTitle: String) = "⚙️ Настройка чата ${chatTitle.escapeHtml()}\nВыбери модель автомобиля:"
    override val setupTypeModelName = "✏️ Введи название модели (например: <i>Haval H7</i>):"
    override fun setupLinkedPrivate(model: String) = "✅ Чат привязан к <b>${model.escapeHtml()}</b>"
    override fun setupLinkedGroup(model: String) = "✅ Чат настроен — <b>${model.escapeHtml()}</b>"
    override fun setupModelAdded(name: String) = "✅ Модель <b>${name.escapeHtml()}</b> добавлена и чат привязан."
    override val botAddedWelcome = "Привет! Я бот для переклички владельцев авто 🚗\nАдминистратор, выполни /setup для привязки этого чата к модели.\nПосле настройки участники смогут регистрироваться командой /checkin."
    override val setupAdminsOnly = "⛔ Настраивать чат могут только администраторы группы."
    override val cmdSetup = "Настроить чат (для администраторов)"
    override val cmdCheckin = "Зарегистрировать свой автомобиль"
    override val cmdStats = "Статистика владельцев"
    override val cmdMe = "Мой профиль"
    override val cmdAdmin = "Управление группами"

    override val noCarsRegistered = "У тебя нет зарегистрированных автомобилей.\nЗайди в чат авто-клуба и используй /checkin."
    override val myCarsHeader = "🚗 Твои автомобили:\n"
    override val selectNewMod = "Выбери новую комплектацию:"
    override val selectOrTypeCity = "Выбери или введи новый город:"
    override val typeModName = "✏️ Введи название комплектации:"
    override val typeCityName = "✏️ Введи название города (начни писать — я покажу подсказки):"
    override val modUpdated = "✅ Комплектация обновлена"
    override fun modUpdatedTo(name: String) = "✅ Комплектация обновлена: <b>${name.escapeHtml()}</b>"
    override val cityUpdated = "✅ Город обновлён"
    override fun cityUpdatedTo(name: String) = "✅ Город обновлён: <b>${name.escapeHtml()}</b>"
    override fun deleteCarConfirm(model: String) = "Удалить <b>${model.escapeHtml()}</b> из профиля? Ты будешь убран из статистики."
    override val carDeleted = "✅ Автомобиль удалён из профиля."

    override fun rollCallMessage(model: String) =
        "📋 <b>Перекличка владельцев ${model.escapeHtml()}!</b>\n\nНапиши /checkin чтобы зарегистрировать свой автомобиль."
    override val rollCallEndedShort = "📋 Перекличка завершена ✓"
    override fun rollCallEndedWithCount(count: Long) = "📋 Перекличка завершена ✓\nОткликнулось: $count."
    override fun chatConfiguredGroup(model: String) = "✅ Чат настроен — <b>${model.escapeHtml()}</b>"

    override val adminPanel = "👤 Панель администратора:"
    override val adminsOnly = "⛔ Доступно только администраторам группы."
    override val noAdminChats = "⚠️ Ты не являешься администратором ни одного настроенного чата.\nДобавь бота в группу и выполни /setup."
    override val chooseGroup = "🚗 Твои группы — выбери для управления:"
    override fun chatInfo(title: String, model: String, rollCallActive: Boolean) =
        "<b>${title.escapeHtml()}</b> — ${model.escapeHtml()}${if (rollCallActive) " (перекличка активна)" else ""}"
    override val rollCallAlreadyActive = "⚠️ Перекличка уже активна!"
    override val confirmRestartRollCall = "Перекличка уже активна. Завершить и начать новую?"
    override fun rollCallStarted(pinned: Boolean) = "✅ Перекличка запущена! " +
        if (pinned) "Сообщение закреплено в группе."
        else "Закрепить сообщение не удалось — проверь, может ли бот закреплять сообщения."
    override val noActiveRollCall = "Нет активной переклички."
    override val rollCallEndedPrivate = "✅ Перекличка завершена."
    override val chatNotFound = "Чат не найден"
    override val deleted = "Удалено ✓"
    override fun modsHeader(model: String) = "⚙️ Комплектации <b>${model.escapeHtml()}</b>:"
    override val modNotFound = "Комплектация не найдена"
    override fun modInfo(name: String, owners: Long) = "⚙️ <b>${name.escapeHtml()}</b>\nВладельцев с этой комплектацией: $owners"
    override val typeNewModName = "✏️ Введи название новой комплектации:"
    override fun typeRenameModName(name: String) = "✏️ Введи новое название для <b>${name.escapeHtml()}</b>:"
    override val modLockedSuperadmin = "🔒 Комплектация используется — только суперадмин"
    override val modDeletedSuperadminOnly = "🔒 Комплектация используется — только суперадмин может удалить"
    override fun modRenamed(name: String) = "✅ Комплектация переименована в <b>${name.escapeHtml()}</b>."
    override fun modAdded(name: String, model: String) = "✅ Комплектация <b>${name.escapeHtml()}</b> добавлена для ${model.escapeHtml()}."
    override fun modAlreadyExists(name: String) = "⚠️ Комплектация <b>${name.escapeHtml()}</b> уже существует."
    override fun modelsHeader(count: Int) = "📋 Модели авто ($count):"
    override val modelNotFound = "Модель не найдена"
    override fun modelInfo(name: String, chats: Int, owners: Long) = "🚗 <b>${name.escapeHtml()}</b>\nЧатов: $chats | Владельцев: $owners"
    override val typeNewModelName = "✏️ Введи название новой модели (например: <i>Haval H7</i>):"
    override fun typeRenameModelName(name: String) = "✏️ Введи новое название для <b>${name.escapeHtml()}</b>:"
    override val modelLockedSuperadmin = "🔒 Модель используется — только суперадмин"
    override fun modelInUseCannotDelete(chats: Int, owners: Long) =
        "🔒 Нельзя удалить: модель используется ($chats чатов, $owners владельцев)"
    override fun modelAlreadyExists(name: String) = "⚠️ Модель с названием <b>${name.escapeHtml()}</b> уже существует."
    override fun modelAdded(name: String) = "✅ Модель <b>${name.escapeHtml()}</b> добавлена."
    override fun modelRenamed(name: String) = "✅ Модель переименована в <b>${name.escapeHtml()}</b>."
    override val superadminOnly = "⛔ Только суперадмин"
    override fun citiesHeader(count: Int) = "🏙 Города ($count):"
    override val cityNotFound = "Город не найден"
    override fun cityInfo(name: String, owners: Long) = "🏙 <b>${name.escapeHtml()}</b>\nВладельцев из этого города: $owners"
    override fun typeRenameCityName(name: String) = "✏️ Введи новое название для города <b>${name.escapeHtml()}</b>:"
    override fun cityAlreadyExists(name: String) = "⚠️ Город <b>${name.escapeHtml()}</b> уже существует."
    override fun cityRenamed(name: String) = "✅ Город переименован в <b>${name.escapeHtml()}</b>."
    override fun cityDeleted(checkins: Long) = "Удалено ✓ (чекины: $checkins)"
    override fun langCurrent(lang: String) = "🌐 Язык группы: ${langName(lang)}. Изменить?"
    override fun langChanged(lang: String) = "✅ Язык изменён: ${langName(lang)}"

    override val cmdWho = "Машина и город участника"
    override fun whoInfo(name: String, model: String, mod: String, city: String) =
        "🚗 <b>${name.escapeHtml()}</b>\nМашина: <b>${model.escapeHtml()}</b>\n" +
        "Комплектация: <b>${mod.escapeHtml()}</b>\nГород: <b>${city.escapeHtml()}</b>"
    override fun whoNotRegistered(name: String, model: String) =
        "У ${name.escapeHtml()} пока не зарегистрирован <b>${model.escapeHtml()}</b>. Регистрация — /checkin."
    override val whoUsage = "Чтобы узнать о другом участнике, отправь /who ответом на его сообщение или напиши /who @username."
    override val whoUnknownUser = "⚠️ Не могу определить, про кого вопрос: сообщение отправлено ботом или от имени чата."

    override val cmdCity = "Участники по городам"
    override val btnCity = "🏙 Город"
    override val peopleChooseCity = "🏙 Выбери город:"
    override fun peopleHeader(city: String, count: Int) = "🏙 <b>${city.escapeHtml()}</b> — участников: $count"
    override val peopleNoData = "В этой группе пока нет зарегистрированных участников. Регистрация — /checkin."
    override fun peopleCityNotFound(city: String) =
        "В этой группе нет участников из города «${city.escapeHtml()}». Выбери город:"
    override val openBotAlert = "Открой личку с ботом и нажми кнопку ещё раз."

    override fun openBotPrompt(mention: String, command: String) =
        "${mention.escapeHtml()}, не получилось ответить: открой личку с ботом и повтори /$command."
    override val btnOpenBot = "💬 Открыть бота"

    override val noCarsForStats = "У тебя нет зарегистрированных авто."
    override val chooseModelForStats = "Выбери модель для статистики:"
    override fun statsMessage(model: String, total: Long, cities: String, mods: String) =
        "📊 <b>${model.escapeHtml()}</b> — $total владельцев\n\nПо городам:\n$cities\n\nПо комплектациям:\n$mods"
    override val noData = "(нет данных)"
    override fun moreCity(count: Int) = "\n…ещё $count городов"
    override fun allCitiesHeader(model: String) = "📄 Все города — <b>${model.escapeHtml()}</b>:\n\n"
    override val chatNotConfiguredStats = "⚠️ Чат не настроен. Используй /setup."
    override fun statsPair(model: String, local: String, global: String) =
        "📊 <b>${model.escapeHtml()}</b>\n\n$local\n\n$global"
    override fun statsLocalHeader(chatTitle: String, total: Long) = "👥 <b>${chatTitle.escapeHtml()}</b> — $total владельцев"
    override fun statsGlobalHeader(total: Long) = "🌍 <b>Все группы</b> — $total владельцев"
    override fun statsSection(header: String, cities: String, mods: String) =
        "$header\n\nПо городам:\n$cities\n\nПо комплектациям:\n$mods"
    override val btnAllGroupCities = "📄 Все города группы"
    override fun btnGroupStats(chatTitle: String) = "👥 По группе «$chatTitle»"
    override fun statsOpenPrivatePrompt(mention: String) = "${mention.escapeHtml()}, статистика — в личке с ботом:"
    override val btnOpenStats = "📊 Открыть статистику"
    override val statsNoAccess = "⛔ Статистика этой группы доступна только её участникам."

    private fun langName(lang: String) = if (lang == "ru") "Русский" else "English"
}

// ─── English ──────────────────────────────────────────────────────────────────

object EnStrings : Strings {

    override val btnBack = "⬅️ Back"
    override val btnOtherMod = "✏️ Other"
    override val btnOtherCity = "✏️ Other city"
    override fun btnSaveCity(prefix: String) = "💾 Save «$prefix»"
    override val btnRegister = "🚗 Register"
    override val btnOpenSetup = "⚙️ Open setup"
    override val btnRollCallStart = "📋 Roll call"
    override val btnRollCallEnd = "⏹ End"
    override val btnMods = "⚙️ Trims"
    override val btnStats = "📊 Statistics"
    override val btnMyGroups = "🚗 My groups"
    override val btnCarModels = "📋 Car models"
    override val btnCities = "🏙 Cities"
    override val btnAdd = "➕ Add"
    override val btnRename = "✏️ Rename"
    override val btnDelete = "🗑 Delete"
    override val btnLockedSuperadmin = "🔒 In use — superadmin only"
    override val btnAddModel = "➕ Add model"
    override val btnAllCities = "📄 All cities"
    override val btnChange = "✏️ Edit"
    override val btnYesDelete = "✅ Yes, delete"
    override val btnCancel = "❌ Cancel"
    override val btnEditMod = "✏️ Trim"
    override val btnEditCity = "✏️ City"
    override val btnTypeManually = "✏️ Type manually"
    override val btnTypeCity = "✏️ Type city"
    override val btnLang = "🌐 Language"
    override val btnLangRu = "🇷🇺 Русский"
    override val btnLangEn = "🇬🇧 English"
    override val btnRestartRollCall = "✅ End and restart"

    override val welcome = "Hi! I'm a bot for car club roll calls 🚗\nTo register, join your car club chat and type /checkin."
    override val chatNotConfiguredPrivate = "⚠️ Chat not configured. Please contact the group administrator."
    override fun alreadyRegistered(chatTitle: String, model: String, mod: String, city: String) =
        "✅ You're counted in <b>${chatTitle.escapeHtml()}</b>.\n" +
        "You're already registered as a <b>${model.escapeHtml()}</b> owner.\nTrim: <b>${mod.escapeHtml()}</b>\nCity: <b>${city.escapeHtml()}</b>"
    override fun step1SelectMod(firstName: String, model: String) =
        "Hi, ${firstName.escapeHtml()}! 👋 Registering you as a <b>${model.escapeHtml()}</b> owner.\n\nStep 1/2 — Choose your trim:"
    override val step1Back = "Step 1/2 — Choose your trim:"
    override val step2SelectCity = "Step 2/2 — What city are you from?"
    override val citiesFound = "Matching cities:"
    override fun cityNotFound(text: String) = "City not found. Save «${text.escapeHtml()}»?"
    override fun registered(model: String, mod: String, city: String) =
        "✅ Registered!\n<b>${model.escapeHtml()}</b> — ${mod.escapeHtml()}, ${city.escapeHtml()}"
    override fun newMemberRegistered(displayName: String, mention: String, mod: String, city: String) =
        "🚗 ${displayName.escapeHtml()} (${mention.escapeHtml()}) registered: ${mod.escapeHtml()}, ${city.escapeHtml()}"
    override val sessionExpired = "Session expired."
    override val sessionExpiredCheckin = "Session expired, please type /checkin again."
    override fun invalidName(maxLength: Int) = "⚠️ The name must be 1 to $maxLength characters. Please enter it again."

    override val chatNotConfiguredGroup = "⚠️ Chat not configured. An administrator must run /setup."
    override fun checkinPrompt(mention: String, model: String) = "${mention.escapeHtml()}, register your <b>${model.escapeHtml()}</b>:"

    override val setupOpenPrivatePrompt = "⚙️ Setup — open the private chat to link a car model:"
    override val setupOpenPrivateBtn = "⚙️ Open setup"
    override fun setupCurrentModel(model: String) =
        "⚙️ Chat is currently linked to <b>${model.escapeHtml()}</b>.\nChoose a new model or add one:"
    override fun setupSelectModel(chatTitle: String) = "⚙️ Setup for ${chatTitle.escapeHtml()}\nChoose a car model:"
    override val setupTypeModelName = "✏️ Enter model name (e.g. <i>Haval H7</i>):"
    override fun setupLinkedPrivate(model: String) = "✅ Chat linked to <b>${model.escapeHtml()}</b>"
    override fun setupLinkedGroup(model: String) = "✅ Chat configured — <b>${model.escapeHtml()}</b>"
    override fun setupModelAdded(name: String) = "✅ Model <b>${name.escapeHtml()}</b> added and chat linked."
    override val botAddedWelcome = "Hi! I'm a car owner roll call bot 🚗\nAdmin, run /setup to link this chat to a car model.\nAfter setup, members can register with /checkin."
    override val setupAdminsOnly = "⛔ Only group administrators can configure this chat."
    override val cmdSetup = "Configure chat (for administrators)"
    override val cmdCheckin = "Register your car"
    override val cmdStats = "Owner statistics"
    override val cmdMe = "My profile"
    override val cmdAdmin = "Manage groups"

    override val noCarsRegistered = "You have no registered cars.\nJoin your car club chat and use /checkin."
    override val myCarsHeader = "🚗 Your cars:\n"
    override val selectNewMod = "Choose a new trim:"
    override val selectOrTypeCity = "Choose or type a new city:"
    override val typeModName = "✏️ Enter trim name:"
    override val typeCityName = "✏️ Enter city name (start typing — I'll show suggestions):"
    override val modUpdated = "✅ Trim updated"
    override fun modUpdatedTo(name: String) = "✅ Trim updated: <b>${name.escapeHtml()}</b>"
    override val cityUpdated = "✅ City updated"
    override fun cityUpdatedTo(name: String) = "✅ City updated: <b>${name.escapeHtml()}</b>"
    override fun deleteCarConfirm(model: String) = "Delete <b>${model.escapeHtml()}</b> from profile? You'll be removed from statistics."
    override val carDeleted = "✅ Car removed from profile."

    override fun rollCallMessage(model: String) =
        "📋 <b>${model.escapeHtml()} owner roll call!</b>\n\nType /checkin to register your car."
    override val rollCallEndedShort = "📋 Roll call ended ✓"
    override fun rollCallEndedWithCount(count: Long) = "📋 Roll call ended ✓\nResponded: $count."
    override fun chatConfiguredGroup(model: String) = "✅ Chat configured — <b>${model.escapeHtml()}</b>"

    override val adminPanel = "👤 Admin panel:"
    override val adminsOnly = "⛔ Group administrators only."
    override val noAdminChats = "⚠️ You are not an administrator of any configured chat.\nAdd the bot to a group and run /setup."
    override val chooseGroup = "🚗 Your groups — choose one to manage:"
    override fun chatInfo(title: String, model: String, rollCallActive: Boolean) =
        "<b>${title.escapeHtml()}</b> — ${model.escapeHtml()}${if (rollCallActive) " (roll call active)" else ""}"
    override val rollCallAlreadyActive = "⚠️ Roll call already active!"
    override val confirmRestartRollCall = "Roll call already active. End and start a new one?"
    override fun rollCallStarted(pinned: Boolean) = "✅ Roll call started! " +
        if (pinned) "Message pinned in the group."
        else "The message could not be pinned — check that the bot is allowed to pin messages."
    override val noActiveRollCall = "No active roll call."
    override val rollCallEndedPrivate = "✅ Roll call ended."
    override val chatNotFound = "Chat not found"
    override val deleted = "Deleted ✓"
    override fun modsHeader(model: String) = "⚙️ Trims for <b>${model.escapeHtml()}</b>:"
    override val modNotFound = "Trim not found"
    override fun modInfo(name: String, owners: Long) = "⚙️ <b>${name.escapeHtml()}</b>\nOwners with this trim: $owners"
    override val typeNewModName = "✏️ Enter new trim name:"
    override fun typeRenameModName(name: String) = "✏️ Enter new name for <b>${name.escapeHtml()}</b>:"
    override val modLockedSuperadmin = "🔒 Trim in use — superadmin only"
    override val modDeletedSuperadminOnly = "🔒 Trim in use — only superadmin can delete"
    override fun modRenamed(name: String) = "✅ Trim renamed to <b>${name.escapeHtml()}</b>."
    override fun modAdded(name: String, model: String) = "✅ Trim <b>${name.escapeHtml()}</b> added for ${model.escapeHtml()}."
    override fun modAlreadyExists(name: String) = "⚠️ Trim <b>${name.escapeHtml()}</b> already exists."
    override fun modelsHeader(count: Int) = "📋 Car models ($count):"
    override val modelNotFound = "Model not found"
    override fun modelInfo(name: String, chats: Int, owners: Long) = "🚗 <b>${name.escapeHtml()}</b>\nChats: $chats | Owners: $owners"
    override val typeNewModelName = "✏️ Enter model name (e.g. <i>Haval H7</i>):"
    override fun typeRenameModelName(name: String) = "✏️ Enter new name for <b>${name.escapeHtml()}</b>:"
    override val modelLockedSuperadmin = "🔒 Model in use — superadmin only"
    override fun modelInUseCannotDelete(chats: Int, owners: Long) =
        "🔒 Cannot delete: model in use ($chats chats, $owners owners)"
    override fun modelAlreadyExists(name: String) = "⚠️ Model named <b>${name.escapeHtml()}</b> already exists."
    override fun modelAdded(name: String) = "✅ Model <b>${name.escapeHtml()}</b> added."
    override fun modelRenamed(name: String) = "✅ Model renamed to <b>${name.escapeHtml()}</b>."
    override val superadminOnly = "⛔ Superadmin only"
    override fun citiesHeader(count: Int) = "🏙 Cities ($count):"
    override val cityNotFound = "City not found"
    override fun cityInfo(name: String, owners: Long) = "🏙 <b>${name.escapeHtml()}</b>\nOwners from this city: $owners"
    override fun typeRenameCityName(name: String) = "✏️ Enter new name for city <b>${name.escapeHtml()}</b>:"
    override fun cityAlreadyExists(name: String) = "⚠️ City <b>${name.escapeHtml()}</b> already exists."
    override fun cityRenamed(name: String) = "✅ City renamed to <b>${name.escapeHtml()}</b>."
    override fun cityDeleted(checkins: Long) = "Deleted ✓ (checkins: $checkins)"
    override fun langCurrent(lang: String) = "🌐 Group language: ${langName(lang)}. Change?"
    override fun langChanged(lang: String) = "✅ Language changed: ${langName(lang)}"

    override val cmdWho = "A member's car and city"
    override fun whoInfo(name: String, model: String, mod: String, city: String) =
        "🚗 <b>${name.escapeHtml()}</b>\nCar: <b>${model.escapeHtml()}</b>\n" +
        "Trim: <b>${mod.escapeHtml()}</b>\nCity: <b>${city.escapeHtml()}</b>"
    override fun whoNotRegistered(name: String, model: String) =
        "${name.escapeHtml()} has no <b>${model.escapeHtml()}</b> registered yet. Register with /checkin."
    override val whoUsage = "To see another member, send /who as a reply to their message or type /who @username."
    override val whoUnknownUser = "⚠️ Can't tell who you mean: that message was sent by a bot or on behalf of a chat."

    override val cmdCity = "Members by city"
    override val btnCity = "🏙 City"
    override val peopleChooseCity = "🏙 Choose a city:"
    override fun peopleHeader(city: String, count: Int) = "🏙 <b>${city.escapeHtml()}</b> — members: $count"
    override val peopleNoData = "No members registered in this group yet. Register with /checkin."
    override fun peopleCityNotFound(city: String) =
        "No members of this group are from “${city.escapeHtml()}”. Choose a city:"
    override val openBotAlert = "Open a private chat with the bot and tap the button again."

    override fun openBotPrompt(mention: String, command: String) =
        "${mention.escapeHtml()}, I couldn't reply: open a private chat with the bot and send /$command again."
    override val btnOpenBot = "💬 Open the bot"

    override val noCarsForStats = "You have no registered cars."
    override val chooseModelForStats = "Choose model for statistics:"
    override fun statsMessage(model: String, total: Long, cities: String, mods: String) =
        "📊 <b>${model.escapeHtml()}</b> — $total owners\n\nBy city:\n$cities\n\nBy trim:\n$mods"
    override val noData = "(no data)"
    override fun moreCity(count: Int) = "\n…$count more cities"
    override fun allCitiesHeader(model: String) = "📄 All cities — <b>${model.escapeHtml()}</b>:\n\n"
    override val chatNotConfiguredStats = "⚠️ Chat not configured. Use /setup."
    override fun statsPair(model: String, local: String, global: String) =
        "📊 <b>${model.escapeHtml()}</b>\n\n$local\n\n$global"
    override fun statsLocalHeader(chatTitle: String, total: Long) = "👥 <b>${chatTitle.escapeHtml()}</b> — $total owners"
    override fun statsGlobalHeader(total: Long) = "🌍 <b>All groups</b> — $total owners"
    override fun statsSection(header: String, cities: String, mods: String) =
        "$header\n\nBy city:\n$cities\n\nBy trim:\n$mods"
    override val btnAllGroupCities = "📄 All group cities"
    override fun btnGroupStats(chatTitle: String) = "👥 Group “$chatTitle”"
    override fun statsOpenPrivatePrompt(mention: String) = "${mention.escapeHtml()}, see the statistics in a private chat:"
    override val btnOpenStats = "📊 Open statistics"
    override val statsNoAccess = "⛔ This group's statistics are available to its members only."

    private fun langName(lang: String) = if (lang == "ru") "Русский" else "English"
}
