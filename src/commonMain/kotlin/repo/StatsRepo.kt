package repo

import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.ResultSet
import io.github.smyrgeorge.sqlx4k.RowMapper
import io.github.smyrgeorge.sqlx4k.Statement
import io.github.smyrgeorge.sqlx4k.ValueEncoderRegistry
import io.github.smyrgeorge.sqlx4k.impl.extensions.asLong
import io.github.smyrgeorge.sqlx4k.impl.extensions.asString

class StatsRepo(private val db: Driver) {

    suspend fun byCities(carModelId: Long): List<CityCount> =
        db.fetchAll(
            Statement.create(
                """SELECT c.name AS city, COUNT(*) AS cnt
                   FROM owners o JOIN cities c ON c.id = o.city_id
                   WHERE o.car_model_id = :mid
                   GROUP BY c.id, c.name
                   ORDER BY cnt DESC"""
            ).bind("mid", carModelId),
            object : RowMapper<CityCount> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = CityCount(
                    city = row.get("city").asString(),
                    count = row.get("cnt").asLong(),
                )
            },
        ).getOrThrow()

    suspend fun byModifications(carModelId: Long): List<ModCount> =
        db.fetchAll(
            Statement.create(
                """SELECT m.name AS modification, COUNT(*) AS cnt
                   FROM owners o JOIN modifications m ON m.id = o.modification_id
                   WHERE o.car_model_id = :mid
                   GROUP BY m.id, m.name
                   ORDER BY cnt DESC"""
            ).bind("mid", carModelId),
            object : RowMapper<ModCount> {
                override fun map(row: ResultSet.Row, converters: ValueEncoderRegistry) = ModCount(
                    modification = row.get("modification").asString(),
                    count = row.get("cnt").asLong(),
                )
            },
        ).getOrThrow()
}
