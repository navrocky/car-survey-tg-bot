package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong

class CarModelRepo(private val db: Driver) {

    private object Mapper : RowMapper<CarModel> {
        override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = CarModel(
            id = row.get("id").asLong(),
            name = row.get("name").asString(),
        )
    }

    suspend fun findAll(): List<CarModel> =
        db.fetchAll("SELECT id, name FROM car_models ORDER BY name", Mapper).getOrThrow()

    suspend fun findById(id: Long): CarModel? =
        db.fetchAll(
            Statement.create("SELECT id, name FROM car_models WHERE id = :id").bind("id", id),
            Mapper,
        ).getOrThrow().firstOrNull()

    suspend fun findByName(name: String): CarModel? =
        db.fetchAll(
            Statement.create("SELECT id, name FROM car_models WHERE name = :name").bind("name", name),
            Mapper,
        ).getOrThrow().firstOrNull()

    suspend fun insert(name: String): Long =
        db.fetchAll(
            Statement.create("INSERT INTO car_models (name) VALUES (:name) RETURNING id").bind("name", name),
            object : RowMapper<Long> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = row.get("id").asLong()
            },
        ).getOrThrow().first()

    suspend fun rename(id: Long, name: String) {
        db.execute(
            Statement.create("UPDATE car_models SET name = :name WHERE id = :id")
                .bind("name", name).bind("id", id)
        ).getOrThrow()
    }

    suspend fun delete(id: Long) {
        db.execute(
            Statement.create("DELETE FROM car_models WHERE id = :id").bind("id", id)
        ).getOrThrow()
    }
}
