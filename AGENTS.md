# AGENTS.md — Инструкции для AI-агентов

## Выпуск релиза (ОБЯЗАТЕЛЬНО)

По команде выпустить релиз — сначала прочитай `docs/releasing.md` целиком и выполняй то, что в нём написано, по шагам. В том числе остановись на согласовании changelog и версии с пользователем: не коммить, не ставь тег и не пушь до его одобрения.

## Теги для идентификации сообщений (ОБЯЗАТЕЛЬНО)

Каждое сообщение в лог и каждый текст исключения **должны начинаться** с уникального 8-символьного hex-тега в угловых скобках:

```kotlin
logger.info { "<a3f1c892> Starting bot..." }
logger.error(throwable = e) { "<1e7b3d96> Fatal error: ${e.message}" }
throw TelegramApiException("<7a1f3b54> Telegram $method failed: ${body.description}")
error("<f4b7e209> Unknown DB_DRIVER '${config.dbDriver}'")
```

**Правила:**
- Тег — ровно 8 hex-символов (0-9, a-f), в скобках `<` и `>`, первым в строке сообщения
- Теги уникальны **во всём проекте** — перед добавлением нового проверь grep-ом что он не занят:
  `grep -r "новый_тег" src/`
- Тег **не меняется** при переименовании, рефакторинге или правке текста сообщения — он идентифицирует место в коде, а не текст
- Для `val msg = ...` который используется и в `logger.error { msg }`, и в `throw Exception(msg)` — тег ставится в `msg` один раз и наследуется обоими
- Все существующие теги зафиксированы ниже — не используй их повторно

**Реестр занятых тегов:**
| Тег | Файл | Описание |
|-----|------|----------|
| `a3f1c892` | Main.kt | Starting bot |
| `7d4e2b10` | Main.kt | Database ready |
| `c5f8a034` | Main.kt | Bot info |
| `1e7b3d96` | Main.kt | Fatal error |
| `8a2f0c51` | LongPoller.kt | Polling started |
| `4b9e6d23` | LongPoller.kt | Conflict warn |
| `f2a85c70` | LongPoller.kt | API error |
| `3c1d9e47` | LongPoller.kt | Network error |
| `6e0b4f82` | LongPoller.kt | Handler error |
| `d9751a3c` | TelegramClient.kt | GET debug |
| `b4c2e861` | TelegramClient.kt | GET network error |
| `05f3a719` | TelegramClient.kt | GET HTTP error |
| `7a1f3b54` | TelegramClient.kt | GET API error |
| `2c6e8d30` | TelegramClient.kt | GET ok |
| `91b5f047` | TelegramClient.kt | POST debug |
| `4d7a2e83` | TelegramClient.kt | POST network error |
| `c0f9b162` | TelegramClient.kt | POST HTTP error |
| `38a4d7e5` | TelegramClient.kt | POST API error |
| `a5e3d079` | TelegramClient.kt | POST ok |
| `1b8f4c96` | UpdateRouter.kt | Bot added to group |
| `7e2d5a31` | UpdateRouter.kt | Group command |
| `3f9c0b68` | UpdateRouter.kt | Private command |
| `d4a7e152` | UpdateRouter.kt | Private text |
| `80b3f6c9` | UpdateRouter.kt | Callback |
| `5c1e8a40` | SurveyHandler.kt | Start no payload |
| `2a7d4f93` | SurveyHandler.kt | Checkin deep-link |
| `b6e0c318` | SurveyHandler.kt | Setup deep-link |
| `9f5a1d72` | SurveyHandler.kt | Unknown payload |
| `4c8b2e06` | SurveyHandler.kt | Chat not configured |
| `e1f7c439` | SurveyHandler.kt | Already registered |
| `0d3a9b65` | SurveyHandler.kt | Starting registration |
| `78c4f201` | SurveyHandler.kt | Mod selected |
| `a9e5b387` | SurveyHandler.kt | City selected |
| `3d0c7f4e` | SurveyHandler.kt | Registration complete |
| `f86a2d15` | CheckinHandler.kt | Chat not configured |
| `c2b9e470` | CheckinHandler.kt | Checkin initiated |
| `51f8a3c6` | AdminHandler.kt | Admin panel |
| `8e1b4d92` | AdminHandler.kt | Roll call started |
| `0a6f3c57` | AdminHandler.kt | Roll call ended |
| `d16b9f30` | AdminHandler.kt | Roll call thread fallback |
| `4e9c1a30` | AdminHandler.kt | Modification deleted |
| `d7b2e894` | AdminHandler.kt | New modification added |
| `7f0d5b63` | SetupHandler.kt | Setup initiated |
| `2b8e4c91` | SetupHandler.kt | Chat linked to model |
| `a3d1f706` | SetupHandler.kt | New car model |
| `e7c41a09` | SetupHandler.kt | Setup rejected (group, not admin) |
| `9b3f6d28` | SetupHandler.kt | Setup deep-link rejected (not admin) |
| `4a8e1c75` | SetupHandler.kt | Setup callback rejected (not admin) |
| `e5c9b024` | ProfileHandler.kt | Profile requested |
| `18f7a3d5` | ProfileHandler.kt | Profile (callback) |
| `6b2e0c84` | ProfileHandler.kt | Edit mod initiated |
| `9d4f7a12` | ProfileHandler.kt | Modification updated |
| `c3a8e560` | ProfileHandler.kt | City updated |
| `5f1b9d47` | ProfileHandler.kt | Car removed |
| `83e0c6f2` | StatsHandler.kt | Stats requested |
| `1a7d4b90` | StatsHandler.kt | Showing stats |
| `f4b7e209` | Database.kt | Unknown DB driver |
| `8c3a5d61` | Migrations.kt | Unknown DB driver |
| `2e0f9b74` | Env.kt | Missing env variable |
| `5e2a9c17` | UpdateRouter.kt | Chat migrated to supergroup |
| `8b4f1d63` | TelegramClient.kt | Plain-text fallback |
| `c9d27e04` | AdminHandler.kt | Admin panel rejected |
| `f1a6b385` | UpdateRouter.kt | Callback rejected (not admin) |
| `a7c3e591` | SurveyHandler.kt | Registration notice thread fallback |
| `d83a5f2c` | SurveyHandler.kt | Check-in not counted (not in chat) |
| `6c1e9b48` | StatsHandler.kt | Cannot delete /stats command |
| `b25d7e90` | StatsHandler.kt | Failed to delete stats prompt |
| `2f7c4a1e` | StatsHandler.kt | Chat stats rejected |
| `4d81c6a2` | BotContext.kt | Cannot get chat administrators |
| `e63b0f95` | AdminHandler.kt | Cannot pin roll call |
| `9a3e6c14` | BotContext.kt | Cannot send ephemeral reply |
| `c47b2d89` | CommandMenu.kt | Cannot register commands |
| `e81f4a2c` | CommandMenu.kt | Cannot reset user commands |
| `2170ed41` | WhoHandler.kt | Who requested |
| `457e27b3` | PrivateReply.kt | Cannot delete command |
| `c2640a21` | PrivateReply.kt | Failed to delete command reply |
| `5e2b2163` | CityHandler.kt | City requested |
| `4b824341` | CityHandler.kt | City list rejected |

## Архитектура

```
Main.kt              → Config → createDatabase() → TelegramClient → BotContext → LongPoller
LongPoller           → UpdateRouter.handle(TgUpdate)
UpdateRouter         → группа: Setup/Checkin/Who/City/Stats | личка: команды + текст | callbacks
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
- Права admin проверяются по `getChatAdministrators` (не `getChatMember` — бот может не быть админом); списки кэшируются на 60 секунд, поэтому снятый админ теряет доступ не мгновенно.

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
    ├── PrivateReply.kt       # ответ на команду группы, видимый только спросившему
    └── handlers/
        ├── SetupHandler.kt   # /setup (группа), setup_<chatId> (личка)
        ├── CheckinHandler.kt # /checkin (группа)
        ├── WhoHandler.kt     # /who (группа)
        ├── CityHandler.kt    # /city (группа), участники по городам из статистики
        ├── SurveyHandler.kt  # регистрация авто (личка)
        ├── AdminHandler.kt   # /admin, перекличка, комплектации (личка)
        ├── ProfileHandler.kt # /me, редактирование, удаление (личка)
        └── StatsHandler.kt   # /stats (везде)
```
