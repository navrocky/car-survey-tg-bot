package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong
import io.github.smyrgeorge.sqlx4k.impl.extensions.asStringOrNull

class ChatRepo(private val db: Driver) {

    private object Mapper : RowMapper<Chat> {
        override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = Chat(
            id = row.get("id").asLong(),
            title = row.get("title").asStringOrNull(),
            carModelId = row.get("car_model_id").asLong(),
        )
    }

    suspend fun findById(chatId: Long): Chat? =
        db.fetchAll(
            Statement.create("SELECT id, title, car_model_id FROM chats WHERE id = :id").bind("id", chatId),
            Mapper,
        ).getOrThrow().firstOrNull()

    suspend fun findAll(): List<Chat> =
        db.fetchAll("SELECT id, title, car_model_id FROM chats ORDER BY title", Mapper).getOrThrow()

    suspend fun upsert(chatId: Long, title: String?, carModelId: Long) {
        db.execute(
            Statement.create(
                """INSERT INTO chats (id, title, car_model_id) VALUES (:id, :title, :mid)
                   ON CONFLICT(id) DO UPDATE SET title = excluded.title, car_model_id = excluded.car_model_id"""
            ).bind("id", chatId).bind("title", title ?: "").bind("mid", carModelId),
        ).getOrThrow()
    }
}
