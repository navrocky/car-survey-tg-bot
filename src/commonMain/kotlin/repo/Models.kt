package repo

data class CarModel(val id: Long, val name: String)

data class Modification(val id: Long, val carModelId: Long, val name: String)

data class City(val id: Long, val name: String)

data class Chat(val id: Long, val title: String?, val carModelId: Long, val lang: String)

data class Owner(
    val id: Long,
    val telegramId: Long,
    val carModelId: Long,
    val username: String?,
    val displayName: String?,
    val modificationId: Long?,
    val cityId: Long?,
)

data class RollCall(
    val id: Long,
    val chatId: Long,
    val messageId: Int?,
    val active: Boolean,
)

data class OwnerFull(
    val owner: Owner,
    val carModel: CarModel,
    val modification: Modification?,
    val city: City?,
)

data class CityWithCount(val id: Long, val name: String, val count: Long)
data class CityCount(val city: String, val count: Long)
data class ModCount(val modification: String, val count: Long)
