package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong
import util.findByNameIgnoreCase

class CityRepo(private val db: Driver) {

    private object Mapper : RowMapper<City> {
        override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = City(
            id = row.get("id").asLong(),
            name = row.get("name").asString(),
        )
    }

    suspend fun search(prefix: String, limit: Int = 5): List<City> =
        db.fetchAll(
            Statement.create(
                "SELECT id, name FROM cities WHERE name LIKE :prefix ORDER BY name LIMIT :lim"
            ).bind("prefix", "$prefix%").bind("lim", limit),
            Mapper,
        ).getOrThrow()

    // chatId == null — по всей модели, иначе только владельцы, учтённые в этой группе
    suspend fun topByModel(carModelId: Long, limit: Int = 10, chatId: Long? = null): List<CityWithCount> =
        db.fetchAll(
            Statement.create(
                """SELECT c.id, c.name, COUNT(*) AS cnt FROM cities c
                   JOIN owners o ON o.city_id = c.id ${chatJoin(chatId)}
                   WHERE o.car_model_id = :mid
                   GROUP BY c.id, c.name
                   ORDER BY cnt DESC, c.name
                   LIMIT :lim"""
            ).bind("mid", carModelId).bind("lim", limit).bindChat(chatId),
            object : RowMapper<CityWithCount> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = CityWithCount(
                    id = row.get("id").asLong(),
                    name = row.get("name").asString(),
                    count = row.get("cnt").asLong(),
                )
            },
        ).getOrThrow()

    suspend fun findByName(name: String): City? =
        findAll().findByNameIgnoreCase(name) { it.name }

    suspend fun findById(id: Long): City? =
        db.fetchAll(
            Statement.create("SELECT id, name FROM cities WHERE id = :id").bind("id", id),
            Mapper,
        ).getOrThrow().firstOrNull()

    suspend fun upsert(name: String): Long {
        val existing = findByName(name)
        if (existing != null) return existing.id
        return db.fetchAll(
            Statement.create("INSERT INTO cities (name) VALUES (:name) RETURNING id").bind("name", name),
            object : RowMapper<Long> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("id").asLong()
            },
        ).getOrThrow().first()
    }

    suspend fun findAll(): List<City> =
        db.fetchAll("SELECT id, name FROM cities ORDER BY name", Mapper).getOrThrow()

    suspend fun rename(id: Long, name: String) {
        db.execute(
            Statement.create("UPDATE cities SET name = :name WHERE id = :id")
                .bind("name", name).bind("id", id)
        ).getOrThrow()
    }

    suspend fun delete(id: Long) {
        db.execute(
            Statement.create("DELETE FROM cities WHERE id = :id").bind("id", id)
        ).getOrThrow()
    }
}
