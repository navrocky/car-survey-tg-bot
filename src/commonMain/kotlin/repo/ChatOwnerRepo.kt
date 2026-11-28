package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong

// Участие владельцев в группах: один владелец (user + модель) может быть учтён в нескольких чатах
class ChatOwnerRepo(private val db: Driver) {

    private object IdMapper : RowMapper<Long> {
        override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("id").asLong()
    }

    suspend fun link(chatId: Long, ownerId: Long) {
        db.execute(
            Statement.create(
                """INSERT INTO chat_owners (chat_id, owner_id) VALUES (:cid, :oid)
                   ON CONFLICT(chat_id, owner_id) DO NOTHING"""
            ).bind("cid", chatId).bind("oid", ownerId),
        ).getOrThrow()
    }

    suspend fun unlinkOwner(ownerId: Long) {
        db.execute(
            Statement.create("DELETE FROM chat_owners WHERE owner_id = :oid").bind("oid", ownerId),
        ).getOrThrow()
    }

    // Группы, где пользователь учтён с этой моделью и которые сейчас привязаны к ней же
    suspend fun chatIdsOfUser(telegramId: Long, carModelId: Long): List<Long> =
        db.fetchAll(
            Statement.create(
                """SELECT c.id AS id FROM chat_owners co
                   JOIN owners o ON o.id = co.owner_id
                   JOIN chats c ON c.id = co.chat_id AND c.car_model_id = o.car_model_id
                   WHERE o.telegram_id = :tid AND o.car_model_id = :mid
                   ORDER BY c.title"""
            ).bind("tid", telegramId).bind("mid", carModelId),
            IdMapper,
        ).getOrThrow()
}
