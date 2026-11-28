package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong

// Фильтр запросов по участникам группы (таблица owners должна иметь алиас o)
fun chatJoin(chatId: Long?): String =
    if (chatId != null) "JOIN chat_owners co ON co.owner_id = o.id AND co.chat_id = :cid" else ""

fun Statement.bindChat(chatId: Long?): Statement = if (chatId != null) bind("cid", chatId) else this

class StatsRepo(private val db: Driver) {

    // chatId == null — по всей модели, иначе только владельцы, учтённые в этой группе
    suspend fun byCities(carModelId: Long, chatId: Long? = null): List<CityCount> =
        db.fetchAll(
            Statement.create(
                """SELECT c.name AS city, COUNT(*) AS cnt
                   FROM owners o JOIN cities c ON c.id = o.city_id ${chatJoin(chatId)}
                   WHERE o.car_model_id = :mid
                   GROUP BY c.id, c.name
                   ORDER BY cnt DESC"""
            ).bind("mid", carModelId).bindChat(chatId),
            object : RowMapper<CityCount> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = CityCount(
                    city = row.get("city").asString(),
                    count = row.get("cnt").asLong(),
                )
            },
        ).getOrThrow()

    suspend fun byModifications(carModelId: Long, chatId: Long? = null): List<ModCount> =
        db.fetchAll(
            Statement.create(
                """SELECT m.name AS modification, COUNT(*) AS cnt
                   FROM owners o JOIN modifications m ON m.id = o.modification_id ${chatJoin(chatId)}
                   WHERE o.car_model_id = :mid
                   GROUP BY m.id, m.name
                   ORDER BY cnt DESC"""
            ).bind("mid", carModelId).bindChat(chatId),
            object : RowMapper<ModCount> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = ModCount(
                    modification = row.get("modification").asString(),
                    count = row.get("cnt").asLong(),
                )
            },
        ).getOrThrow()
}
