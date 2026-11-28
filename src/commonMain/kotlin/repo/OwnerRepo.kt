package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLongOrNull

class OwnerRepo(private val db: Driver) {

    private object Mapper : RowMapper<Owner> {
        override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = Owner(
            id = row.get("id").asLong(),
            telegramId = row.get("telegram_id").asLong(),
            carModelId = row.get("car_model_id").asLong(),
            username = row.get("username").asStringOrNull(),
            displayName = row.get("display_name").asStringOrNull(),
            modificationId = row.get("modification_id").asLongOrNull(),
            cityId = row.get("city_id").asLongOrNull(),
        )
    }

    suspend fun findByUserAndModel(telegramId: Long, carModelId: Long): Owner? =
        db.fetchAll(
            Statement.create(
                """SELECT id, telegram_id, car_model_id, username, display_name, modification_id, city_id
                   FROM owners WHERE telegram_id = :tid AND car_model_id = :mid"""
            ).bind("tid", telegramId).bind("mid", carModelId),
            Mapper,
        ).getOrThrow().firstOrNull()

    // Username запоминается при регистрации и мог перейти другому — берём самую свежую запись.
    // Username в Telegram только латиницей, поэтому LOWER() в SQLite годится
    suspend fun findByUsernameAndModel(username: String, carModelId: Long): Owner? =
        db.fetchAll(
            Statement.create(
                """SELECT id, telegram_id, car_model_id, username, display_name, modification_id, city_id
                   FROM owners WHERE LOWER(username) = LOWER(:username) AND car_model_id = :mid
                   ORDER BY updated_at DESC"""
            ).bind("username", username).bind("mid", carModelId),
            Mapper,
        ).getOrThrow().firstOrNull()

    // Участники группы из одного города
    suspend fun findByCity(carModelId: Long, cityId: Long, chatId: Long): List<Owner> =
        db.fetchAll(
            Statement.create(
                """SELECT o.id AS id, o.telegram_id AS telegram_id, o.car_model_id AS car_model_id,
                          o.username AS username, o.display_name AS display_name,
                          o.modification_id AS modification_id, o.city_id AS city_id
                   FROM owners o ${chatJoin(chatId)}
                   WHERE o.car_model_id = :mid AND o.city_id = :city
                   ORDER BY o.display_name, o.id"""
            ).bind("mid", carModelId).bind("city", cityId).bindChat(chatId),
            Mapper,
        ).getOrThrow()

    suspend fun findAllByUser(telegramId: Long): List<Owner> =
        db.fetchAll(
            Statement.create(
                """SELECT id, telegram_id, car_model_id, username, display_name, modification_id, city_id
                   FROM owners WHERE telegram_id = :tid ORDER BY car_model_id"""
            ).bind("tid", telegramId),
            Mapper,
        ).getOrThrow()

    suspend fun upsert(
        telegramId: Long,
        carModelId: Long,
        username: String?,
        displayName: String?,
        modificationId: Long?,
        cityId: Long?,
    ): Long =
        db.fetchAll(
            Statement.create(
                """INSERT INTO owners (telegram_id, car_model_id, username, display_name, modification_id, city_id)
                   VALUES (:tid, :mid, :username, :display_name, :mod_id, :city_id)
                   ON CONFLICT(telegram_id, car_model_id) DO UPDATE SET
                     username = excluded.username,
                     display_name = excluded.display_name,
                     modification_id = excluded.modification_id,
                     city_id = excluded.city_id,
                     updated_at = CURRENT_TIMESTAMP
                   RETURNING id"""
            )
                .bind("tid", telegramId)
                .bind("mid", carModelId)
                .bind("username", username ?: "")
                .bind("display_name", displayName ?: "")
                .bind("mod_id", modificationId ?: 0L)
                .bind("city_id", cityId ?: 0L),
            object : RowMapper<Long> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("id").asLong()
            },
        ).getOrThrow().first()

    suspend fun updateModification(ownerId: Long, modificationId: Long) {
        db.execute(
            Statement.create(
                "UPDATE owners SET modification_id = :mid, updated_at = CURRENT_TIMESTAMP WHERE id = :id"
            ).bind("mid", modificationId).bind("id", ownerId),
        ).getOrThrow()
    }

    suspend fun updateCity(ownerId: Long, cityId: Long) {
        db.execute(
            Statement.create(
                "UPDATE owners SET city_id = :cid, updated_at = CURRENT_TIMESTAMP WHERE id = :id"
            ).bind("cid", cityId).bind("id", ownerId),
        ).getOrThrow()
    }

    suspend fun delete(ownerId: Long) {
        db.execute(Statement.create("DELETE FROM owners WHERE id = :id").bind("id", ownerId)).getOrThrow()
    }

    suspend fun countByModel(carModelId: Long, chatId: Long? = null): Long =
        db.fetchAll(
            Statement.create("SELECT COUNT(*) AS cnt FROM owners o ${chatJoin(chatId)} WHERE o.car_model_id = :mid")
                .bind("mid", carModelId).bindChat(chatId),
            object : RowMapper<Long> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("cnt").asLong()
            },
        ).getOrThrow().first()

    suspend fun countByModification(modId: Long): Long =
        db.fetchAll(
            Statement.create("SELECT COUNT(*) AS cnt FROM owners WHERE modification_id = :mid").bind("mid", modId),
            object : RowMapper<Long> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("cnt").asLong()
            },
        ).getOrThrow().first()

    suspend fun countByCity(cityId: Long): Long =
        db.fetchAll(
            Statement.create("SELECT COUNT(*) AS cnt FROM owners WHERE city_id = :cid").bind("cid", cityId),
            object : RowMapper<Long> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("cnt").asLong()
            },
        ).getOrThrow().first()
}
