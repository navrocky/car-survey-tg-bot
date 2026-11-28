package bot

sealed class BotStep {
    data object Idle : BotStep()

    // --- Регистрация / редактирование авто (в личке) ---
    data class AwaitModification(val carModelId: Long, val sourceChatId: Long) : BotStep()
    data class AwaitCity(val carModelId: Long, val sourceChatId: Long, val modificationId: Long) : BotStep()
    // Пользователь печатает название города вручную
    data class AwaitCityText(val carModelId: Long, val sourceChatId: Long, val modificationId: Long) : BotStep()

    // Редактирование существующего профиля
    data class EditModification(val ownerId: Long, val carModelId: Long) : BotStep()
    data class EditCity(val ownerId: Long, val carModelId: Long) : BotStep()
    data class EditCityText(val ownerId: Long, val carModelId: Long) : BotStep()

    // --- Администрирование (в личке) ---
    data class AwaitNewCarModel(val targetChatId: Long, val threadId: Int?) : BotStep()
    data class AwaitNewModName(val carModelId: Long, val targetChatId: Long) : BotStep()
    data object AwaitNewCarModelAdmin : BotStep()
    data class AwaitRenameCarModel(val modelId: Long) : BotStep()
    data class AwaitRenameModification(val modId: Long, val carModelId: Long, val chatId: Long) : BotStep()
    data class AwaitRenameCity(val cityId: Long) : BotStep()
}

class StateManager {
    private val states = mutableMapOf<Long, BotStep>()

    fun get(userId: Long): BotStep = states[userId] ?: BotStep.Idle
    fun set(userId: Long, step: BotStep) { states[userId] = step }
    fun clear(userId: Long) { states.remove(userId) }
}
