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
