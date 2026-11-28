package db

import io.github.smyrgeorge.sqlx4k.impl.migrate.MigrationFile

private val postgresMigrations: List<MigrationFile> = listOf(
    MigrationFile(
        "001_init.sql",
        """
        CREATE TABLE IF NOT EXISTS car_models (
            id   BIGSERIAL PRIMARY KEY,
            name TEXT NOT NULL UNIQUE
        );

        CREATE TABLE IF NOT EXISTS modifications (
            id           BIGSERIAL PRIMARY KEY,
            car_model_id BIGINT NOT NULL REFERENCES car_models(id) ON DELETE CASCADE,
            name         TEXT   NOT NULL
        );

        CREATE TABLE IF NOT EXISTS cities (
            id   BIGSERIAL PRIMARY KEY,
            name TEXT NOT NULL UNIQUE
        );

        CREATE TABLE IF NOT EXISTS chats (
            id           BIGINT PRIMARY KEY,
            title        TEXT,
            car_model_id BIGINT NOT NULL REFERENCES car_models(id)
        );

        CREATE TABLE IF NOT EXISTS owners (
            id              BIGSERIAL PRIMARY KEY,
            telegram_id     BIGINT NOT NULL,
            car_model_id    BIGINT NOT NULL REFERENCES car_models(id),
            username        TEXT,
            display_name    TEXT,
            modification_id BIGINT REFERENCES modifications(id),
            city_id         BIGINT REFERENCES cities(id),
            created_at      TIMESTAMP NOT NULL DEFAULT NOW(),
            updated_at      TIMESTAMP NOT NULL DEFAULT NOW(),
            UNIQUE(telegram_id, car_model_id)
        );

        CREATE TABLE IF NOT EXISTS roll_calls (
            id         BIGSERIAL PRIMARY KEY,
            chat_id    BIGINT  NOT NULL,
            message_id INTEGER,
            active     BOOLEAN NOT NULL DEFAULT TRUE,
            created_at TIMESTAMP NOT NULL DEFAULT NOW(),
            closed_at  TIMESTAMP
        );
        """.trimIndent(),
    ),
    MigrationFile(
        "002_cascade.sql",
        """
        ALTER TABLE owners DROP CONSTRAINT IF EXISTS owners_car_model_id_fkey;
        ALTER TABLE owners ADD CONSTRAINT owners_car_model_id_fkey FOREIGN KEY (car_model_id) REFERENCES car_models(id) ON DELETE CASCADE;
        ALTER TABLE owners DROP CONSTRAINT IF EXISTS owners_modification_id_fkey;
        ALTER TABLE owners ADD CONSTRAINT owners_modification_id_fkey FOREIGN KEY (modification_id) REFERENCES modifications(id) ON DELETE CASCADE;
        ALTER TABLE owners DROP CONSTRAINT IF EXISTS owners_city_id_fkey;
        ALTER TABLE owners ADD CONSTRAINT owners_city_id_fkey FOREIGN KEY (city_id) REFERENCES cities(id) ON DELETE CASCADE;
        ALTER TABLE chats DROP CONSTRAINT IF EXISTS chats_car_model_id_fkey;
        ALTER TABLE chats ADD CONSTRAINT chats_car_model_id_fkey FOREIGN KEY (car_model_id) REFERENCES car_models(id) ON DELETE CASCADE;
        ALTER TABLE roll_calls ADD CONSTRAINT roll_calls_chat_id_fkey FOREIGN KEY (chat_id) REFERENCES chats(id) ON DELETE CASCADE;
        """.trimIndent(),
    ),
    MigrationFile(
        "003_lang.sql",
        """
        ALTER TABLE chats ADD COLUMN lang TEXT NOT NULL DEFAULT 'en';
        """.trimIndent(),
    ),
    MigrationFile(
        "004_thread.sql",
        """
        ALTER TABLE chats ADD COLUMN thread_id INTEGER NOT NULL DEFAULT 0;
        """.trimIndent(),
    ),
    MigrationFile(
        "005_roll_call_participants.sql",
        """
        CREATE TABLE IF NOT EXISTS roll_call_participants (
            roll_call_id BIGINT NOT NULL REFERENCES roll_calls(id) ON DELETE CASCADE,
            telegram_id  BIGINT NOT NULL,
            created_at   TIMESTAMP NOT NULL DEFAULT NOW(),
            PRIMARY KEY (roll_call_id, telegram_id)
        );
        """.trimIndent(),
    ),
    MigrationFile(
        "006_chat_owners.sql",
        """
        CREATE TABLE IF NOT EXISTS chat_owners (
            chat_id    BIGINT NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
            owner_id   BIGINT NOT NULL REFERENCES owners(id) ON DELETE CASCADE,
            created_at TIMESTAMP NOT NULL DEFAULT NOW(),
            PRIMARY KEY (chat_id, owner_id)
        );
        CREATE INDEX IF NOT EXISTS chat_owners_owner_idx ON chat_owners(owner_id);
        INSERT INTO chat_owners (chat_id, owner_id)
        SELECT c.id, o.id
        FROM owners o JOIN chats c ON c.car_model_id = o.car_model_id
        WHERE (SELECT COUNT(*) FROM chats c2 WHERE c2.car_model_id = o.car_model_id) = 1;
        """.trimIndent(),
    ),
)

private val sqliteMigrations: List<MigrationFile> = listOf(
    MigrationFile(
        "001_init.sql",
        """
        CREATE TABLE IF NOT EXISTS car_models (
            id   INTEGER PRIMARY KEY,
            name TEXT NOT NULL UNIQUE
        );

        CREATE TABLE IF NOT EXISTS modifications (
            id           INTEGER PRIMARY KEY,
            car_model_id INTEGER NOT NULL REFERENCES car_models(id) ON DELETE CASCADE,
            name         TEXT    NOT NULL
        );

        CREATE TABLE IF NOT EXISTS cities (
            id   INTEGER PRIMARY KEY,
            name TEXT NOT NULL UNIQUE
        );

        CREATE TABLE IF NOT EXISTS chats (
            id           INTEGER PRIMARY KEY,
            title        TEXT,
            car_model_id INTEGER NOT NULL REFERENCES car_models(id)
        );

        CREATE TABLE IF NOT EXISTS owners (
            id              INTEGER PRIMARY KEY,
            telegram_id     INTEGER NOT NULL,
            car_model_id    INTEGER NOT NULL REFERENCES car_models(id),
            username        TEXT,
            display_name    TEXT,
            modification_id INTEGER REFERENCES modifications(id),
            city_id         INTEGER REFERENCES cities(id),
            created_at      TEXT NOT NULL DEFAULT (datetime('now')),
            updated_at      TEXT NOT NULL DEFAULT (datetime('now')),
            UNIQUE(telegram_id, car_model_id)
        );

        CREATE TABLE IF NOT EXISTS roll_calls (
            id         INTEGER PRIMARY KEY,
            chat_id    INTEGER NOT NULL,
            message_id INTEGER,
            active     INTEGER NOT NULL DEFAULT 1,
            created_at TEXT NOT NULL DEFAULT (datetime('now')),
            closed_at  TEXT
        );
        """.trimIndent(),
    ),
    MigrationFile(
        "002_cascade.sql",
        """
        PRAGMA foreign_keys = OFF;

        CREATE TABLE owners_new (
            id              INTEGER PRIMARY KEY,
            telegram_id     INTEGER NOT NULL,
            car_model_id    INTEGER NOT NULL REFERENCES car_models(id) ON DELETE CASCADE,
            username        TEXT,
            display_name    TEXT,
            modification_id INTEGER REFERENCES modifications(id) ON DELETE CASCADE,
            city_id         INTEGER REFERENCES cities(id) ON DELETE CASCADE,
            created_at      TEXT NOT NULL DEFAULT (datetime('now')),
            updated_at      TEXT NOT NULL DEFAULT (datetime('now')),
            UNIQUE(telegram_id, car_model_id)
        );
        INSERT INTO owners_new SELECT id, telegram_id, car_model_id, username, display_name, modification_id, city_id, created_at, updated_at FROM owners;
        DROP TABLE owners;
        ALTER TABLE owners_new RENAME TO owners;

        CREATE TABLE chats_new (
            id           INTEGER PRIMARY KEY,
            title        TEXT,
            car_model_id INTEGER NOT NULL REFERENCES car_models(id) ON DELETE CASCADE
        );
        INSERT INTO chats_new SELECT id, title, car_model_id FROM chats;
        DROP TABLE chats;
        ALTER TABLE chats_new RENAME TO chats;

        CREATE TABLE roll_calls_new (
            id         INTEGER PRIMARY KEY,
            chat_id    INTEGER NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
            message_id INTEGER,
            active     INTEGER NOT NULL DEFAULT 1,
            created_at TEXT NOT NULL DEFAULT (datetime('now')),
            closed_at  TEXT
        );
        INSERT INTO roll_calls_new SELECT id, chat_id, message_id, active, created_at, closed_at FROM roll_calls;
        DROP TABLE roll_calls;
        ALTER TABLE roll_calls_new RENAME TO roll_calls;

        PRAGMA foreign_keys = ON;
        """.trimIndent(),
    ),
    MigrationFile(
        "003_lang.sql",
        """
        ALTER TABLE chats ADD COLUMN lang TEXT NOT NULL DEFAULT 'en';
        """.trimIndent(),
    ),
    MigrationFile(
        "004_thread.sql",
        """
        ALTER TABLE chats ADD COLUMN thread_id INTEGER NOT NULL DEFAULT 0;
        """.trimIndent(),
    ),
    MigrationFile(
        "005_roll_call_participants.sql",
        """
        CREATE TABLE IF NOT EXISTS roll_call_participants (
            roll_call_id INTEGER NOT NULL REFERENCES roll_calls(id) ON DELETE CASCADE,
            telegram_id  INTEGER NOT NULL,
            created_at   TEXT NOT NULL DEFAULT (datetime('now')),
            PRIMARY KEY (roll_call_id, telegram_id)
        );
        """.trimIndent(),
    ),
    MigrationFile(
        "006_chat_owners.sql",
        """
        CREATE TABLE IF NOT EXISTS chat_owners (
            chat_id    INTEGER NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
            owner_id   INTEGER NOT NULL REFERENCES owners(id) ON DELETE CASCADE,
            created_at TEXT NOT NULL DEFAULT (datetime('now')),
            PRIMARY KEY (chat_id, owner_id)
        );
        CREATE INDEX IF NOT EXISTS chat_owners_owner_idx ON chat_owners(owner_id);
        INSERT INTO chat_owners (chat_id, owner_id)
        SELECT c.id, o.id
        FROM owners o JOIN chats c ON c.car_model_id = o.car_model_id
        WHERE (SELECT COUNT(*) FROM chats c2 WHERE c2.car_model_id = o.car_model_id) = 1;
        """.trimIndent(),
    ),
)

fun migrationsFor(driver: String): List<MigrationFile> = when (driver) {
    "postgres" -> postgresMigrations
    "sqlite" -> sqliteMigrations
    else -> error("<8c3a5d61> Unknown DB_DRIVER '$driver'")
}
