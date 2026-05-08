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
