package bot

import repo.City
import repo.CityWithCount
import repo.Modification
import telegram.InlineButton
import telegram.InlineKeyboard

object Keyboards {

    fun modifications(
        mods: List<Modification>,
        s: Strings,
        showOther: Boolean = true,
        backCallbackData: String? = null,
    ): InlineKeyboard {
        val buttons = mods.map { InlineButton(text = it.name, callbackData = "mod:${it.id}") }
        val rows = buttons.chunked(2).toMutableList()
        if (showOther) rows += listOf(InlineButton(text = s.btnOtherMod, callbackData = "mod_other:0"))
        if (backCallbackData != null) rows += listOf(InlineButton(s.btnBack, callbackData = backCallbackData))
        return InlineKeyboard(rows)
    }

    fun cities(cities: List<City>, s: Strings, prefix: String? = null): InlineKeyboard {
        val buttons = cities.map { InlineButton(text = it.name, callbackData = "city:${it.id}") }
        val rows = buttons.map { listOf(it) }.toMutableList()
        if (prefix != null && prefix.length >= 2) {
            rows += listOf(InlineButton(text = s.btnSaveCity(prefix), callbackData = "city_save:0"))
        }
        rows += listOf(InlineButton(text = s.btnOtherCity, callbackData = "city_manual:0"))
        return InlineKeyboard(rows)
    }

    fun topCities(cities: List<CityWithCount>, s: Strings, backCallbackData: String? = null): InlineKeyboard {
        val rows = cities.map { listOf(InlineButton("${it.name} (${it.count})", callbackData = "city:${it.id}")) }.toMutableList()
        rows += listOf(InlineButton(s.btnOtherCity, callbackData = "city_manual:0"))
        if (backCallbackData != null) rows += listOf(InlineButton(s.btnBack, callbackData = backCallbackData))
        return InlineKeyboard(rows)
    }

    fun registered(s: Strings): InlineKeyboard = InlineKeyboard(listOf(
        listOf(
            InlineButton(s.btnChange, callbackData = "me:0"),
            InlineButton(s.btnStats, callbackData = "stats_inline:0"),
        ),
    ))

    fun ownerActions(ownerId: Long, s: Strings): InlineKeyboard = InlineKeyboard(listOf(
        listOf(
            InlineButton(s.btnEditMod, callbackData = "edit_mod:$ownerId"),
            InlineButton(s.btnEditCity, callbackData = "edit_city:$ownerId"),
        ),
        listOf(InlineButton(s.btnDelete, callbackData = "rm_car:$ownerId")),
    ))

    fun confirmDelete(ownerId: Long, s: Strings): InlineKeyboard = InlineKeyboard(listOf(
        listOf(
            InlineButton(s.btnYesDelete, callbackData = "rm_car_ok:$ownerId"),
            InlineButton(s.btnCancel, callbackData = "rm_car_cancel:$ownerId"),
        ),
    ))

    fun adminTopMenu(isSuperAdmin: Boolean, s: Strings): InlineKeyboard {
        val row1 = listOf(
            InlineButton(s.btnMyGroups, callbackData = "admin_groups:0"),
            InlineButton(s.btnCarModels, callbackData = "admin_models:0"),
        )
        val rows = mutableListOf(row1)
        if (isSuperAdmin) rows += listOf(InlineButton(s.btnCities, callbackData = "admin_cities:0"))
        return InlineKeyboard(rows)
    }

    fun adminChatMenu(chatId: Long, s: Strings): InlineKeyboard = InlineKeyboard(listOf(
        listOf(
            InlineButton(s.btnRollCallStart, callbackData = "rollcall:$chatId"),
            InlineButton(s.btnRollCallEnd, callbackData = "endrollcall:$chatId"),
        ),
        listOf(
            InlineButton(s.btnMods, callbackData = "mods_menu:$chatId"),
            InlineButton(s.btnStats, callbackData = "stats_admin:$chatId"),
        ),
        listOf(
            InlineButton(s.btnLang, callbackData = "chat_lang:$chatId"),
        ),
        listOf(InlineButton(s.btnBack, callbackData = "admin_groups:0")),
    ))

    fun modsMenu(mods: List<Modification>, chatId: Long, s: Strings): InlineKeyboard {
        val rows = mods.map { listOf(InlineButton(it.name, callbackData = "mod_action:$chatId:${it.id}")) }.toMutableList()
        rows += listOf(listOf(InlineButton(s.btnAdd, callbackData = "mod_add:$chatId")))
        rows += listOf(listOf(InlineButton(s.btnBack, callbackData = "admin_chat:$chatId")))
        return InlineKeyboard(rows)
    }

    fun modActions(chatId: Long, modId: Long, canEdit: Boolean, s: Strings): InlineKeyboard {
        val rows = mutableListOf<List<InlineButton>>()
        if (canEdit) {
            rows += listOf(
                InlineButton(s.btnRename, callbackData = "mod_rename:$chatId:$modId"),
                InlineButton(s.btnDelete, callbackData = "mod_del:$chatId:$modId"),
            )
        } else {
            rows += listOf(InlineButton(s.btnLockedSuperadmin, callbackData = "noop:0"))
        }
        rows += listOf(listOf(InlineButton(s.btnBack, callbackData = "mods_menu:$chatId")))
        return InlineKeyboard(rows)
    }

    fun carModelList(models: List<repo.CarModel>, s: Strings): InlineKeyboard {
        val rows = models.map { listOf(InlineButton(it.name, callbackData = "admin_model:${it.id}")) }.toMutableList()
        rows += listOf(listOf(InlineButton(s.btnAddModel, callbackData = "admin_model_add:0")))
        rows += listOf(listOf(InlineButton(s.btnBack, callbackData = "admin_top:0")))
        return InlineKeyboard(rows)
    }

    fun carModelActions(modelId: Long, canEdit: Boolean, s: Strings): InlineKeyboard {
        val rows = mutableListOf<List<InlineButton>>()
        if (canEdit) {
            rows += listOf(
                InlineButton(s.btnRename, callbackData = "admin_model_rename:$modelId"),
                InlineButton(s.btnDelete, callbackData = "admin_model_del:$modelId"),
            )
        } else {
            rows += listOf(InlineButton(s.btnLockedSuperadmin, callbackData = "noop:0"))
        }
        rows += listOf(listOf(InlineButton(s.btnBack, callbackData = "admin_models:0")))
        return InlineKeyboard(rows)
    }

    fun adminCityList(cities: List<City>, s: Strings): InlineKeyboard {
        val rows = cities.map { listOf(InlineButton(it.name, callbackData = "admin_city:${it.id}")) }.toMutableList()
        rows += listOf(listOf(InlineButton(s.btnBack, callbackData = "admin_top:0")))
        return InlineKeyboard(rows)
    }

    fun adminCityActions(cityId: Long, s: Strings): InlineKeyboard = InlineKeyboard(listOf(
        listOf(
            InlineButton(s.btnRename, callbackData = "admin_city_rename:$cityId"),
            InlineButton(s.btnDelete, callbackData = "admin_city_del:$cityId"),
        ),
        listOf(InlineButton(s.btnBack, callbackData = "admin_cities:0")),
    ))

    fun langMenu(chatId: Long, s: Strings): InlineKeyboard = InlineKeyboard(listOf(
        listOf(
            InlineButton(s.btnLangRu, callbackData = "chat_lang_set:ru:$chatId"),
            InlineButton(s.btnLangEn, callbackData = "chat_lang_set:en:$chatId"),
        ),
        listOf(InlineButton(s.btnBack, callbackData = "admin_chat:$chatId")),
    ))

    fun chatList(chats: List<Pair<Long, String>>, s: Strings): InlineKeyboard {
        val rows = chats.map { (id, title) -> listOf(InlineButton("🚗 $title", callbackData = "admin_chat:$id")) }
            .toMutableList()
        rows += listOf(listOf(InlineButton(s.btnBack, callbackData = "admin_top:0")))
        return InlineKeyboard(rows)
    }

    // threadId — тема группы, где выполнен /setup (0 = General)
    fun modelList(models: List<repo.CarModel>, targetChatId: Long, threadId: Int?, s: Strings): InlineKeyboard {
        val tid = threadId ?: 0
        val rows = models.map { listOf(InlineButton(it.name, callbackData = "model_select:${it.id}:$targetChatId:$tid")) }
            .toMutableList()
        rows += listOf(listOf(InlineButton(s.btnAddModel, callbackData = "model_new:$targetChatId:$tid")))
        return InlineKeyboard(rows)
    }

    fun peopleCities(chatId: Long, cities: List<CityWithCount>, page: Int, pages: Int): InlineKeyboard {
        val buttons = cities.map { InlineButton("${it.name} (${it.count})", callbackData = "people:$chatId:${it.id}:0") }
        val rows = buttons.chunked(2).toMutableList()
        if (pages > 1) rows += pageRow(page, pages) { "people_cities:$chatId:$it" }
        return InlineKeyboard(rows)
    }

    fun people(chatId: Long, cityId: Long, page: Int, pages: Int, s: Strings): InlineKeyboard {
        val rows = mutableListOf<List<InlineButton>>()
        if (pages > 1) rows += pageRow(page, pages) { "people:$chatId:$cityId:$it" }
        rows += listOf(InlineButton(s.btnCities, callbackData = "people_cities:$chatId:0"))
        return InlineKeyboard(rows)
    }

    // «⬅️ 2/3 ➡️»; callbackData — по номеру страницы (с нуля)
    private fun pageRow(page: Int, pages: Int, callbackData: (Int) -> String): List<InlineButton> = listOfNotNull(
        if (page > 0) InlineButton("⬅️", callbackData = callbackData(page - 1)) else null,
        InlineButton("${page + 1}/$pages", callbackData = "noop:0"),
        if (page < pages - 1) InlineButton("➡️", callbackData = callbackData(page + 1)) else null,
    )

    // localChatId/localMore — кнопка городов группы; globalMore — всех городов; groups — (chatId, название);
    // peopleChatId — кнопка «участники по городам» (только под статистикой в самой группе)
    fun stats(
        carModelId: Long,
        localChatId: Long?,
        localMore: Boolean,
        globalMore: Boolean,
        groups: List<Pair<Long, String>>,
        peopleChatId: Long?,
        s: Strings,
    ): InlineKeyboard? {
        val rows = mutableListOf<List<InlineButton>>()
        if (localChatId != null && localMore) {
            rows += listOf(InlineButton(s.btnAllGroupCities, callbackData = "stats_cities:$carModelId:$localChatId"))
        }
        if (globalMore) rows += listOf(InlineButton(s.btnAllCities, callbackData = "stats_cities:$carModelId:0"))
        if (peopleChatId != null) rows += listOf(InlineButton(s.btnCity, callbackData = "people_cities:$peopleChatId:0"))
        rows += groups.map { (id, title) -> listOf(InlineButton(s.btnGroupStats(title), callbackData = "stats_chat:$id")) }
        return if (rows.isEmpty()) null else InlineKeyboard(rows)
    }

    fun modDeleteList(mods: List<Modification>, chatId: Long, s: Strings): InlineKeyboard {
        val rows = mods.map { listOf(InlineButton("🗑 ${it.name}", callbackData = "mod_del:${chatId}:${it.id}")) }
            .toMutableList()
        rows += listOf(listOf(InlineButton(s.btnBack, callbackData = "mods_menu:$chatId")))
        return InlineKeyboard(rows)
    }
}
