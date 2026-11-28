package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong
import util.findByNameIgnoreCase

class ModificationRepo(private val db: Driver) {

    private object Mapper : RowMapper<Modification> {
        override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = Modification(
            id = row.get("id").asLong(),
            carModelId = row.get("car_model_id").asLong(),
            name = row.get("name").asString(),
        )
    }

    suspend fun findByModel(carModelId: Long): List<Modification> =
        db.fetchAll(
            Statement.create("SELECT id, car_model_id, name FROM modifications WHERE car_model_id = :mid ORDER BY name")
                .bind("mid", carModelId),
            Mapper,
        ).getOrThrow()

    suspend fun findById(id: Long): Modification? =
        db.fetchAll(
            Statement.create("SELECT id, car_model_id, name FROM modifications WHERE id = :id").bind("id", id),
            Mapper,
        ).getOrThrow().firstOrNull()

    suspend fun findByName(carModelId: Long, name: String): Modification? =
        findByModel(carModelId).findByNameIgnoreCase(name) { it.name }

    // Без дублей: существующая комплектация (без учёта регистра) или новая
    suspend fun findOrInsert(carModelId: Long, name: String): Modification =
        findByName(carModelId, name) ?: Modification(insert(carModelId, name), carModelId, name)

    suspend fun insert(carModelId: Long, name: String): Long =
        db.fetchAll(
            Statement.create(
                "INSERT INTO modifications (car_model_id, name) VALUES (:mid, :name) RETURNING id"
            ).bind("mid", carModelId).bind("name", name),
            object : RowMapper<Long> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("id").asLong()
            },
        ).getOrThrow().first()

    suspend fun rename(id: Long, name: String) {
        db.execute(
            Statement.create("UPDATE modifications SET name = :name WHERE id = :id")
                .bind("name", name).bind("id", id)
        ).getOrThrow()
    }

    suspend fun delete(id: Long) {
        db.execute(Statement.create("DELETE FROM modifications WHERE id = :id").bind("id", id)).getOrThrow()
    }
}
