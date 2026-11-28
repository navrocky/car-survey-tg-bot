package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asInt
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong

class ChatRepo(private val db: Driver) {

    private object Mapper : RowMapper<Chat> {
        override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = Chat(
            id = row.get("id").asLong(),
            title = row.get("title").asStringOrNull(),
            carModelId = row.get("car_model_id").asLong(),
            lang = row.get("lang").asString(),
            // 0 в БД = General / не форум
            threadId = row.get("thread_id").asInt().takeIf { it != 0 },
        )
    }

    private val columns = "id, title, car_model_id, lang, thread_id"

    suspend fun findById(chatId: Long): Chat? =
        db.fetchAll(
            Statement.create("SELECT $columns FROM chats WHERE id = :id").bind("id", chatId),
            Mapper,
        ).getOrThrow().firstOrNull()

    suspend fun findAll(): List<Chat> =
        db.fetchAll("SELECT $columns FROM chats ORDER BY title", Mapper).getOrThrow()

    suspend fun upsert(chatId: Long, title: String?, carModelId: Long, lang: String = "en", threadId: Int? = null) {
        db.execute(
            Statement.create(
                """INSERT INTO chats (id, title, car_model_id, lang, thread_id) VALUES (:id, :title, :mid, :lang, :tid)
                   ON CONFLICT(id) DO UPDATE SET title = excluded.title, car_model_id = excluded.car_model_id,
                       lang = excluded.lang, thread_id = excluded.thread_id"""
            ).bind("id", chatId).bind("title", title ?: "").bind("mid", carModelId).bind("lang", lang)
                .bind("tid", threadId ?: 0),
        ).getOrThrow()
    }

    // Перенос настроек чата на новый id (группа → супергруппа). Идемпотентно: если старой записи
    // нет — ничего не делает и возвращает false. Существующую запись нового чата не перетирает.
    suspend fun migrate(oldId: Long, newId: Long): Boolean {
        if (findById(oldId) == null) return false
        db.transaction {
            execute(
                Statement.create(
                    """INSERT INTO chats (id, title, car_model_id, lang, thread_id)
                       SELECT :new, title, car_model_id, lang, thread_id FROM chats WHERE id = :old
                       ON CONFLICT(id) DO NOTHING"""
                ).bind("new", newId).bind("old", oldId)
            ).getOrThrow()
            execute(
                Statement.create("UPDATE roll_calls SET chat_id = :new WHERE chat_id = :old")
                    .bind("new", newId).bind("old", oldId)
            ).getOrThrow()
            // Копируем, а не UPDATE: участник мог уже отметиться под новым id
            execute(
                Statement.create(
                    """INSERT INTO chat_owners (chat_id, owner_id)
                       SELECT :new, owner_id FROM chat_owners WHERE chat_id = :old
                       ON CONFLICT(chat_id, owner_id) DO NOTHING"""
                ).bind("new", newId).bind("old", oldId)
            ).getOrThrow()
            execute(Statement.create("DELETE FROM chat_owners WHERE chat_id = :old").bind("old", oldId)).getOrThrow()
            execute(Statement.create("DELETE FROM chats WHERE id = :old").bind("old", oldId)).getOrThrow()
        }
        return true
    }

    suspend fun updateLang(chatId: Long, lang: String) {
        db.execute(
            Statement.create("UPDATE chats SET lang = :lang WHERE id = :id")
                .bind("lang", lang).bind("id", chatId)
        ).getOrThrow()
    }
}
