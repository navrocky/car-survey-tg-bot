# AGENTS.md — Инструкции для AI-агентов

## Архитектура

```
Main.kt              → Config → createDatabase() → TelegramClient → BotContext → LongPoller
LongPoller           → UpdateRouter.handle(TgUpdate)
UpdateRouter         → группа: Setup/Checkin/Stats | личка: команды + текст | callbacks
BotContext           → все хендлеры + репозитории + StateManager
```

**Ключевые инварианты:**
- Все DB-операции — suspend-функции через sqlx4k `Driver` (без KSP/кодогенерации)
- Telegram API — raw HTTP через Ktor Curl engine + kotlinx.serialization
- State machine хранится in-memory в `StateManager` (map userId → BotStep); при рестарте сбрасывается — это допустимо
- Один пользователь → один `Owner` на `(telegram_id, car_model_id)`; один и тот же Owner шарится между всеми чатами этой модели

## Почему так

| Решение | Причина |
|---|---|
| Kotlin Native | Малый footprint (~5 МБ vs ~50 МБ JVM), быстрый старт |
| sqlx4k без KSP | KSP добавляет сложность сборки; raw RowMapper достаточен для этого проекта |
| Curl engine | Единственный полнофункциональный HTTP engine для linuxX64 в Ktor |
| Раздельные миграции sqlite/postgres | Синтаксис DDL отличается (AUTOINCREMENT vs SERIAL, datetime vs NOW()) |
| deep-link checkin_chatId_userId | senderId в payload — только для уникальности; регистрируется тот, кто кликнул |

## Как добавить новую команду в группе

1. Добавить обработку в `UpdateRouter.handleGroupMessage()` → `"mycommand" -> ctx.myHandler.handle(msg)`
2. Создать `bot/handlers/MyHandler.kt`
3. Добавить поле в `BotContext.kt`

## Как добавить новую команду в личке

1. Добавить в `UpdateRouter.handlePrivateMessage()` → `"mycommand" -> ctx.myHandler.handle(msg)`
2. Создать/обновить хендлер
3. Если нужна клавиатура — добавить в `bot/Keyboards.kt`

## Как добавить новый callback action

1. Добавить в `UpdateRouter.handleCallback()` → `"my_action" -> ctx.myHandler.onMyAction(cb, long(1))`
2. В хендлере реализовать `suspend fun onMyAction(cb: TgCallbackQuery, param: Long)`
3. Формат callback_data: `"action:param1:param2"` (через двоеточие)

## Как добавить новую SQL-миграцию

Создать файлы:
- `db/migrations/sqlite/V00N__description.sql`
- `db/migrations/postgres/V00N__description.sql`

Номер N должен быть строго больше предыдущего. sqlx4k применяет миграции в порядке имён файлов.

**Синтаксические отличия:**

| Операция | SQLite | PostgreSQL |
|---|---|---|
| Auto-increment PK | `INTEGER PRIMARY KEY` | `BIGSERIAL PRIMARY KEY` |
| Текущее время | `datetime('now')` | `NOW()` |
| Upsert | `INSERT OR REPLACE` или `ON CONFLICT ... DO UPDATE` | `ON CONFLICT ... DO UPDATE` |

## Как переключить БД

Только через переменные окружения — см. README. Код менять не нужно.

## Ограничения

- `StateManager` in-memory: при перезапуске бота незавершённые диалоги теряются. Пользователю нужно начать заново.
- Один экземпляр бота (нет горизонтального масштабирования для state machine).
- `getChatMember` для проверки прав admin делает HTTP-запрос при каждом вызове `/admin` — при большом количестве чатов может быть медленно.

## Структура файлов

```
src/commonMain/kotlin/
├── Main.kt
├── config/Config.kt          # env-конфиг
├── db/Database.kt            # фабрика Driver (postgres/sqlite)
├── telegram/
│   ├── TelegramModels.kt     # data classes для Telegram API
│   ├── TelegramClient.kt     # Ktor-based API wrapper
│   ├── LongPoller.kt         # getUpdates loop
│   └── UpdateRouter.kt       # диспетчер update → handlers
├── repo/
│   ├── Models.kt             # domain data classes
│   ├── CarModelRepo.kt
│   ├── ModificationRepo.kt
│   ├── CityRepo.kt
│   ├── ChatRepo.kt
│   ├── OwnerRepo.kt
│   ├── RollCallRepo.kt
│   └── StatsRepo.kt
└── bot/
    ├── BotContext.kt         # DI-контейнер
    ├── StateManager.kt       # in-memory FSM
    ├── Keyboards.kt          # InlineKeyboard builders
    └── handlers/
        ├── SetupHandler.kt   # /setup (группа), setup_<chatId> (личка)
        ├── CheckinHandler.kt # /checkin (группа)
        ├── SurveyHandler.kt  # регистрация авто (личка)
        ├── AdminHandler.kt   # /admin, перекличка, комплектации (личка)
        ├── ProfileHandler.kt # /me, редактирование, удаление (личка)
        └── StatsHandler.kt   # /stats (везде)
```
