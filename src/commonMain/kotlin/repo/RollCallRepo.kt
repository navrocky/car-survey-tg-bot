package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asBoolean
import io.github.smyrgeorge.sqlx4k.impl.extensions.asInt
import io.github.smyrgeorge.sqlx4k.impl.extensions.asIntOrNull
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong

class RollCallRepo(private val db: Driver) {

    private object Mapper : RowMapper<RollCall> {
        override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = RollCall(
            id = row.get("id").asLong(),
            chatId = row.get("chat_id").asLong(),
            messageId = row.get("message_id").asIntOrNull(),
            active = row.get("active").asBoolean(),
        )
    }

    suspend fun findActive(chatId: Long): RollCall? =
        db.fetchAll(
            Statement.create(
                "SELECT id, chat_id, message_id, active FROM roll_calls WHERE chat_id = :cid AND active = TRUE"
            ).bind("cid", chatId),
            Mapper,
        ).getOrThrow().firstOrNull()

    suspend fun create(chatId: Long): Long =
        db.fetchAll(
            Statement.create(
                "INSERT INTO roll_calls (chat_id) VALUES (:cid) RETURNING id"
            ).bind("cid", chatId),
            object : RowMapper<Long> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("id").asLong()
            },
        ).getOrThrow().first()

    suspend fun setMessageId(rollCallId: Long, messageId: Int) {
        db.execute(
            Statement.create(
                "UPDATE roll_calls SET message_id = :mid WHERE id = :id"
            ).bind("mid", messageId).bind("id", rollCallId),
        ).getOrThrow()
    }

    suspend fun addParticipant(rollCallId: Long, telegramId: Long) {
        db.execute(
            Statement.create(
                """INSERT INTO roll_call_participants (roll_call_id, telegram_id) VALUES (:rid, :tid)
                   ON CONFLICT(roll_call_id, telegram_id) DO NOTHING"""
            ).bind("rid", rollCallId).bind("tid", telegramId),
        ).getOrThrow()
    }

    suspend fun countParticipants(rollCallId: Long): Long =
        db.fetchAll(
            Statement.create("SELECT COUNT(*) AS cnt FROM roll_call_participants WHERE roll_call_id = :rid")
                .bind("rid", rollCallId),
            object : RowMapper<Long> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("cnt").asLong()
            },
        ).getOrThrow().first()

    suspend fun close(rollCallId: Long) {
        db.execute(
            Statement.create(
                "UPDATE roll_calls SET active = FALSE, closed_at = CURRENT_TIMESTAMP WHERE id = :id"
            ).bind("id", rollCallId),
        ).getOrThrow()
    }
}
