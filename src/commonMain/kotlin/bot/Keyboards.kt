package bot

import repo.City
import repo.Modification
import telegram.InlineButton
import telegram.InlineKeyboard

object Keyboards {

    fun modifications(
        mods: List<Modification>,
        showOther: Boolean = true,
        backCallbackData: String? = null,
    ): InlineKeyboard {
        val buttons = mods.map { InlineButton(text = it.name, callbackData = "mod:${it.id}") }
        val rows = buttons.chunked(2).toMutableList()
        if (showOther) {
            rows += listOf(InlineButton(text = "✏️ Другая", callbackData = "mod_other:0"))
        }
        if (backCallbackData != null) {
            rows += listOf(InlineButton("⬅️ Назад", callbackData = backCallbackData))
        }
        return InlineKeyboard(rows)
    }

    fun cities(cities: List<City>, prefix: String? = null): InlineKeyboard {
        val buttons = cities.map { InlineButton(text = it.name, callbackData = "city:${it.id}") }
        val rows = buttons.map { listOf(it) }.toMutableList()
        if (prefix != null && prefix.length >= 2) {
            rows += listOf(InlineButton(text = "💾 Сохранить «$prefix»", callbackData = "city_save:0"))
        }
        rows += listOf(InlineButton(text = "✏️ Другой город", callbackData = "city_manual:0"))
        return InlineKeyboard(rows)
    }

    fun topCities(cities: List<repo.CityWithCount>, backCallbackData: String? = null): InlineKeyboard {
        val rows = cities.map { listOf(InlineButton("${it.name} (${it.count})", callbackData = "city:${it.id}")) }.toMutableList()
        rows += listOf(InlineButton("✏️ Другой город", callbackData = "city_manual:0"))
        if (backCallbackData != null) {
            rows += listOf(InlineButton("⬅️ Назад", callbackData = backCallbackData))
        }
        return InlineKeyboard(rows)
    }

    fun registered(carModelName: String): InlineKeyboard = InlineKeyboard(
        listOf(
            listOf(
                InlineButton("✏️ Изменить", callbackData = "me:0"),
                InlineButton("📊 Статистика", callbackData = "stats_inline:0"),
            ),
        )
    )

    fun ownerActions(ownerId: Long): InlineKeyboard = InlineKeyboard(
        listOf(
            listOf(
                InlineButton("✏️ Комплектация", callbackData = "edit_mod:$ownerId"),
                InlineButton("✏️ Город", callbackData = "edit_city:$ownerId"),
            ),
            listOf(InlineButton("🗑 Удалить", callbackData = "rm_car:$ownerId")),
        )
    )

    fun confirmDelete(ownerId: Long): InlineKeyboard = InlineKeyboard(
        listOf(
            listOf(
                InlineButton("✅ Да, удалить", callbackData = "rm_car_ok:$ownerId"),
                InlineButton("❌ Отмена", callbackData = "rm_car_cancel:$ownerId"),
            ),
        )
    )

    fun adminTopMenu(isSuperAdmin: Boolean): InlineKeyboard {
        val row1 = listOf(
            InlineButton("🚗 Мои группы", callbackData = "admin_groups:0"),
            InlineButton("📋 Модели авто", callbackData = "admin_models:0"),
        )
        val rows = mutableListOf(row1)
        if (isSuperAdmin) {
            rows += listOf(InlineButton("🏙 Города", callbackData = "admin_cities:0"))
        }
        return InlineKeyboard(rows)
    }

    fun adminChatMenu(chatId: Long): InlineKeyboard = InlineKeyboard(
        listOf(
            listOf(
                InlineButton("📋 Перекличку", callbackData = "rollcall:$chatId"),
                InlineButton("⏹ Завершить", callbackData = "endrollcall:$chatId"),
            ),
            listOf(
                InlineButton("⚙️ Комплектации", callbackData = "mods_menu:$chatId"),
                InlineButton("📊 Статистика", callbackData = "stats_admin:$chatId"),
            ),
            listOf(InlineButton("⬅️ Назад", callbackData = "admin_groups:0")),
        )
    )

    fun modsMenu(mods: List<Modification>, chatId: Long): InlineKeyboard {
        val rows =
            mods.map { listOf(InlineButton(it.name, callbackData = "mod_action:$chatId:${it.id}")) }.toMutableList()
        rows += listOf(listOf(InlineButton("➕ Добавить", callbackData = "mod_add:$chatId")))
        rows += listOf(listOf(InlineButton("⬅️ Назад", callbackData = "admin_chat:$chatId")))
        return InlineKeyboard(rows)
    }

    fun modActions(chatId: Long, modId: Long, canEdit: Boolean): InlineKeyboard {
        val rows = mutableListOf<List<InlineButton>>()
        if (canEdit) {
            rows += listOf(
                InlineButton("✏️ Переименовать", callbackData = "mod_rename:$chatId:$modId"),
                InlineButton("🗑 Удалить", callbackData = "mod_del:$chatId:$modId"),
            )
        } else {
            rows += listOf(InlineButton("🔒 Используется — только суперадмин", callbackData = "noop:0"))
        }
        rows += listOf(listOf(InlineButton("⬅️ Назад", callbackData = "mods_menu:$chatId")))
        return InlineKeyboard(rows)
    }

    fun carModelList(models: List<repo.CarModel>): InlineKeyboard {
        val rows = models.map { listOf(InlineButton(it.name, callbackData = "admin_model:${it.id}")) }.toMutableList()
        rows += listOf(listOf(InlineButton("➕ Добавить модель", callbackData = "admin_model_add:0")))
        rows += listOf(listOf(InlineButton("⬅️ Назад", callbackData = "admin_top:0")))
        return InlineKeyboard(rows)
    }

    fun carModelActions(modelId: Long, canEdit: Boolean): InlineKeyboard {
        val rows = mutableListOf<List<InlineButton>>()
        if (canEdit) {
            rows += listOf(
                InlineButton("✏️ Переименовать", callbackData = "admin_model_rename:$modelId"),
                InlineButton("🗑 Удалить", callbackData = "admin_model_del:$modelId"),
            )
        } else {
            rows += listOf(InlineButton("🔒 Используется — только суперадмин", callbackData = "noop:0"))
        }
        rows += listOf(listOf(InlineButton("⬅️ Назад", callbackData = "admin_models:0")))
        return InlineKeyboard(rows)
    }

    fun adminCityList(cities: List<City>): InlineKeyboard {
        val rows = cities.map { listOf(InlineButton(it.name, callbackData = "admin_city:${it.id}")) }.toMutableList()
        rows += listOf(listOf(InlineButton("⬅️ Назад", callbackData = "admin_top:0")))
        return InlineKeyboard(rows)
    }

    fun adminCityActions(cityId: Long): InlineKeyboard = InlineKeyboard(
        listOf(
            listOf(
                InlineButton("✏️ Переименовать", callbackData = "admin_city_rename:$cityId"),
                InlineButton("🗑 Удалить", callbackData = "admin_city_del:$cityId"),
            ),
            listOf(InlineButton("⬅️ Назад", callbackData = "admin_cities:0")),
        )
    )

    fun modDeleteList(mods: List<Modification>, chatId: Long): InlineKeyboard {
        val rows = mods.map { listOf(InlineButton("🗑 ${it.name}", callbackData = "mod_del:${chatId}:${it.id}")) }
            .toMutableList()
        rows += listOf(listOf(InlineButton("⬅️ Назад", callbackData = "mods_menu:$chatId")))
        return InlineKeyboard(rows)
    }

    fun chatList(chats: List<Pair<Long, String>>): InlineKeyboard {
        val rows = chats.map { (id, title) -> listOf(InlineButton("🚗 $title", callbackData = "admin_chat:$id")) }
            .toMutableList()
        rows += listOf(listOf(InlineButton("⬅️ Назад", callbackData = "admin_top:0")))
        return InlineKeyboard(rows)
    }

    fun modelList(models: List<repo.CarModel>, targetChatId: Long): InlineKeyboard {
        val rows = models.map { listOf(InlineButton(it.name, callbackData = "model_select:${it.id}:$targetChatId")) }
            .toMutableList()
        rows += listOf(listOf(InlineButton("➕ Новая модель", callbackData = "model_new:$targetChatId")))
        return InlineKeyboard(rows)
    }

    fun statsFull(carModelId: Long): InlineKeyboard = InlineKeyboard(
        listOf(
            listOf(InlineButton("📄 Все города", callbackData = "stats_cities:$carModelId")),
        )
    )
}
