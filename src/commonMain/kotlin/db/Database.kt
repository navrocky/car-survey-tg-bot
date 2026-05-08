package db

import config.Config
import io.github.smyrgeorge.sqlx4k.Driver
import io.github.smyrgeorge.sqlx4k.postgres.PostgreSQL
import io.github.smyrgeorge.sqlx4k.sqlite.SQLite

suspend fun createDatabase(config: Config): Driver {
    val db: Driver = when (config.dbDriver) {
        "postgres" -> PostgreSQL(
            url = config.dbUrl,
            username = config.dbUsername,
            password = config.dbPassword,
        )
        "sqlite" -> SQLite(url = config.dbUrl)
        else -> error("Unknown DB_DRIVER '${config.dbDriver}'. Use 'postgres' or 'sqlite'.")
    }
    db.migrate(path = "./db/migrations/${config.dbDriver}").getOrThrow()
    return db
}
