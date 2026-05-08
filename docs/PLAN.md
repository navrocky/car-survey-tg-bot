# Car Survey Telegram Bot — Kotlin Native Plan

## Context

Телеграм-бот для авто-клубов на Kotlin Native (linuxX64). Бот сидит в групповых чатах, проводит перекличку владельцев авто, собирает статистику (модель, модификация, город). Статистика общая между всеми чатами одной модели.

**Разделение**: в группе только `/setup` (привязка чата к модели) и `/checkin` (отправляет пользователя в личку). Вся работа с ботом — в личном чате: регистрация, профиль, статистика, управление для админа.

**Стек**: Kotlin Native + Ktor client (Curl engine) + Kotlinx serialization + sqlx4k (postgres + sqlite)

---

## Версии зависимостей

```toml
[versions]
kotlin                = "2.1.21"
ktor                  = "3.1.3"
kotlinx-coroutines    = "1.9.0"
kotlinx-serialization = "1.7.3"
sqlx4k                = "1.7.4"

[libraries]
ktor-client-core              = { module = "io.ktor:ktor-client-core", version.ref = "ktor" }
ktor-client-curl              = { module = "io.ktor:ktor-client-curl", version.ref = "ktor" }
ktor-client-content-negotiation = { module = "io.ktor:ktor-client-content-negotiation", version.ref = "ktor" }
ktor-serialization-json       = { module = "io.ktor:ktor-serialization-kotlinx-json", version.ref = "ktor" }
kotlinx-coroutines            = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "kotlinx-coroutines" }
kotlinx-serialization-json    = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "kotlinx-serialization" }
sqlx4k-postgres               = { module = "io.github.smyrgeorge:sqlx4k-postgres", version.ref = "sqlx4k" }
sqlx4k-sqlite                 = { module = "io.github.smyrgeorge:sqlx4k-sqlite", version.ref = "sqlx4k" }
```

---

## Структура проекта

```
car-survey-tg-bot/
├── gradle/libs.versions.toml
├── src/commonMain/
│   ├── kotlin/
│   │   ├── Main.kt
│   │   ├── config/Config.kt
│   │   ├── db/Database.kt               # factory: PostgreSQL или SQLite
│   │   ├── telegram/
│   │   │   ├── TelegramModels.kt
│   │   │   ├── TelegramClient.kt
│   │   │   ├── LongPoller.kt
│   │   │   └── UpdateRouter.kt
│   │   ├── repo/
│   │   │   ├── CarModelRepo.kt
│   │   │   ├── ChatRepo.kt
│   │   │   ├── OwnerRepo.kt
│   │   │   └── StatsRepo.kt
│   │   └── bot/
│   │       ├── BotContext.kt
│   │       ├── StateManager.kt
│   │       ├── Keyboards.kt
│   │       └── handlers/
│   │           ├── SetupHandler.kt      # /setup — только в группе
│   │           ├── CheckinHandler.kt    # /checkin — в группе, отправляет в личку
│   │           ├── AdminHandler.kt      # /admin + rollcall/mods — только в личке
│   │           ├── SurveyHandler.kt     # регистрация авто — только в личке
│   │           ├── ProfileHandler.kt    # /me — только в личке
│   │           └── StatsHandler.kt      # /stats — личка и группа
│   └── resources/db/migrations/
│       └── V001__init.sql
├── build.gradle.kts
└── settings.gradle.kts
```

---

## build.gradle.kts

```kotlin
plugins {
    kotlin("multiplatform") version "2.1.21"
    kotlin("plugin.serialization") version "2.1.21"
}

kotlin {
    linuxX64 {
        binaries { executable { entryPoint = "main" } }
    }
    macosArm64 {
        binaries { executable { entryPoint = "main" } }
    }
    sourceSets {
        commonMain.dependencies {
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.curl)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.json)
            implementation(libs.kotlinx.coroutines)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.sqlx4k.postgres)
            implementation(libs.sqlx4k.sqlite)
        }
    }
}
```

---

## База данных

### V001__init.sql

```sql
CREATE TABLE IF NOT EXISTS car_models (
    id   INTEGER PRIMARY KEY,
    name TEXT NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS modifications (
    id           INTEGER PRIMARY KEY,
    car_model_id INTEGER NOT NULL REFERENCES car_models(id),
    name         TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS cities (
    id   INTEGER PRIMARY KEY,
    name TEXT NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS chats (
    id           BIGINT PRIMARY KEY,
    title        TEXT,
    car_model_id INTEGER NOT NULL REFERENCES car_models(id)
);

CREATE TABLE IF NOT EXISTS owners (
    id              BIGSERIAL PRIMARY KEY,
    telegram_id     BIGINT NOT NULL,
    car_model_id    INTEGER NOT NULL,
    username        TEXT,
    display_name    TEXT,
    modification_id INTEGER REFERENCES modifications(id),
    city_id         INTEGER REFERENCES cities(id),
    created_at      TIMESTAMP DEFAULT NOW(),
    updated_at      TIMESTAMP DEFAULT NOW(),
    UNIQUE(telegram_id, car_model_id)
);

CREATE TABLE IF NOT EXISTS roll_calls (
    id         BIGSERIAL PRIMARY KEY,
    chat_id    BIGINT NOT NULL,
    message_id INTEGER,
    active     BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT NOW(),
    closed_at  TIMESTAMP
);
```

### Database.kt

```kotlin
fun createDatabase(config: Config): QueryExecutor = when (config.dbDriver) {
    "postgres" -> PostgreSQL(url = config.dbUrl, username = config.dbUsername, password = config.dbPassword)
    "sqlite"   -> SQLite(url = config.dbUrl)
    else -> error("Unknown DB driver: ${config.dbDriver}")
}
```

---

## Telegram API

### TelegramModels.kt (основные типы)

```kotlin
@Serializable data class TgUpdate(
    @SerialName("update_id") val updateId: Long,
    val message: TgMessage? = null,
    @SerialName("callback_query") val callbackQuery: TgCallbackQuery? = null
)
@Serializable data class TgMessage(
    @SerialName("message_id") val messageId: Int,
    val from: TgUser? = null,
    val chat: TgChat,
    val text: String? = null
)
@Serializable data class TgChat(val id: Long, val type: String, val title: String? = null)
@Serializable data class TgUser(
    val id: Long,
    @SerialName("first_name") val firstName: String,
    @SerialName("last_name") val lastName: String? = null,
    val username: String? = null
)
@Serializable data class TgCallbackQuery(
    val id: String, val from: TgUser, val message: TgMessage? = null, val data: String? = null
)
@Serializable data class InlineKeyboard(
    @SerialName("inline_keyboard") val rows: List<List<InlineButton>>
)
@Serializable data class InlineButton(
    val text: String,
    @SerialName("callback_data") val callbackData: String? = null,
    val url: String? = null
)
```

### TelegramClient.kt (методы)

```kotlin
suspend fun getUpdates(offset: Long? = null, timeout: Int = 30): List<TgUpdate>
suspend fun sendMessage(chatId: Long, text: String, markup: InlineKeyboard? = null, parseMode: String? = "HTML"): TgMessage
suspend fun editMessageText(chatId: Long, messageId: Int, text: String, markup: InlineKeyboard? = null): TgMessage
suspend fun answerCallbackQuery(callbackQueryId: String, text: String? = null)
suspend fun pinChatMessage(chatId: Long, messageId: Int)
suspend fun getChatMember(chatId: Long, userId: Long): TgChatMember
```

---

## State machine (StateManager.kt)

```kotlin
sealed class BotStep {
    data object Idle : BotStep()
    // Регистрация / редактирование авто (в личке):
    data class AwaitModification(val carModelId: Long, val sourceChatId: Long) : BotStep()
    data class AwaitCity(val carModelId: Long, val sourceChatId: Long, val modificationId: Long) : BotStep()
    data class AwaitCityText(val carModelId: Long, val sourceChatId: Long, val modificationId: Long) : BotStep()
    data class EditModification(val ownerId: Long, val carModelId: Long) : BotStep()
    data class EditCity(val ownerId: Long, val carModelId: Long) : BotStep()
    // Управление ботом (admin, в личке):
    data class AwaitNewModName(val carModelId: Long, val targetChatId: Long) : BotStep()
    data class AwaitNewCarModel(val targetChatId: Long) : BotStep()  // используется из /setup
}
```

---

## UpdateRouter (UpdateRouter.kt)

```kotlin
suspend fun handle(update: TgUpdate) {
    val msg = update.message
    val cb  = update.callbackQuery
    when {
        cb  != null                          -> handleCallback(cb)
        msg != null && msg.isGroup()         -> handleGroupCommand(msg)
        msg != null && msg.isPrivate()       -> handlePrivate(msg)
    }
}

// Группа: только /setup и /checkin
private suspend fun handleGroupCommand(msg: TgMessage) {
    if (!msg.text.orEmpty().startsWith("/")) return
    val cmd = msg.commandName()
    when (cmd) {
        "setup"   -> ctx.setup.handleSetup(msg)
        "checkin" -> ctx.checkin.handleCheckin(msg)
        "stats"   -> ctx.stats.handleStats(msg)   // опционально, read-only
    }
}

// Личка: все остальные команды + state-based текст
private suspend fun handlePrivate(msg: TgMessage) {
    if (msg.text.orEmpty().startsWith("/")) {
        val cmd = msg.commandName()
        when (cmd) {
            "start" -> ctx.survey.handleStart(msg)   // deep-link entry point
            "me"    -> ctx.profile.handleMe(msg)
            "stats" -> ctx.stats.handleStats(msg)
            "admin" -> ctx.admin.handleAdmin(msg)
        }
    } else {
        ctx.survey.handleText(msg)   // state-based: город, новая модель, новая комплектация
    }
}

// Callbacks: обрабатываются везде
private suspend fun handleCallback(cb: TgCallbackQuery) {
    val parts = cb.data?.split(":") ?: return
    when (parts[0]) {
        "mod"          -> ctx.survey.onModSelected(cb, parts[1].toLong())
        "city"         -> ctx.survey.onCitySelected(cb, parts[1].toLong())
        "city_manual"  -> ctx.survey.onCityManual(cb)
        "save_city"    -> ctx.survey.onSaveCityText(cb)
        "model_select" -> ctx.setup.onModelSelected(cb, parts[1].toLong())
        "model_new"    -> ctx.setup.onNewModel(cb)
        "rm_car"       -> ctx.profile.onRemoveCar(cb, parts[1].toLong())
        "rm_car_ok"    -> ctx.profile.onRemoveCarConfirm(cb, parts[1].toLong())
        "edit_mod"     -> ctx.profile.onEditMod(cb, parts[1].toLong())
        "edit_city"    -> ctx.profile.onEditCity(cb, parts[1].toLong())
        "stats_cities" -> ctx.stats.onFullCities(cb, parts[1].toLong())
        // Admin callbacks (в личке):
        "admin_chat"   -> ctx.admin.onChatSelected(cb, parts[1].toLong())
        "rollcall"     -> ctx.admin.onRollCall(cb, parts[1].toLong())
        "endrollcall"  -> ctx.admin.onEndRollCall(cb, parts[1].toLong())
        "mods_menu"    -> ctx.admin.onModsMenu(cb, parts[1].toLong())
        "mod_add"      -> ctx.admin.onModAdd(cb, parts[1].toLong())
        "mod_del"      -> ctx.admin.onModDel(cb, parts[1].toLong(), parts[2].toLong())
    }
}
```

---

## Пользовательский флоу

### В группе: `/setup` (admin)

```
Admin: /setup
Bot (в группе): "Настройка — перейди в личку:" [⚙️ Открыть настройку]
  → URL-кнопка: t.me/BotName?start=setup_<chatId>

Bot (в личке admin):
  "Настройка чата «Haval H7 Owners RU»
   Выбери модель:" [Haval H7] [Haval H9] [+ Новая]
Admin: [+ Новая] → Bot: "Введи название модели:"
Admin: "Haval H7" → Bot: "Чат привязан к Haval H7 ✅"
Bot (в группе): "Чат настроен — Haval H7 ✅"
```

### В группе: `/checkin` (любой пользователь)

```
Алексей: /checkin
Bot (в группе): "@Aleksey, зарегистрируй свой Haval H7:"
  [🚗 Зарегистрироваться]  ← URL-кнопка: t.me/BotName?start=checkin_<chatId>_<alekseyUserId>
  (сообщение удаляется через ~30 сек, чтобы не засорять чат)
```

**Формат deep-link payload**: `checkin_<chatId>_<senderId>`

`senderId` — Telegram ID того, кто отправил `/checkin`. Включается в payload **только как метка**, но не используется для регистрации. Это нужно, чтобы каждый вызов `/checkin` давал уникальную ссылку и не кэшировался Telegram.

**Ключевое правило**: бот всегда регистрирует того, кто **кликнул** по ссылке (`message.from.id`), а не того, чей ID указан в payload. Если Иван нажал на кнопку из сообщения Алексея — регистрируется Иван. Никто не может испортить или заменить чужую анкету.

```kotlin
// SurveyHandler.handleStart:
fun handleStart(msg: TgMessage) {
    val payload = msg.text?.removePrefix("/start ")  // "checkin_<chatId>_<senderId>"
    if (payload?.startsWith("checkin_") == true) {
        val parts = payload.split("_")
        val chatId = parts[1].toLong()
        // parts[2] = senderId — игнорируем, используем только для уникальности ссылки
        val registrant = msg.from!!  // всегда регистрируем того, кто нажал
        startCheckinFlow(registrant, chatId)
    }
}
```

### В личке: регистрация (`/start checkin_<chatId>_<senderId>`)

```
Bot: "Привет, Иван! Регистрирую тебя как владельца Haval H7.

Шаг 1/2 — Комплектация:"
  [1.5T CVT Comfort] [2.0T DCT Elite] [✏️ Другая]

User: [2.0T DCT Elite]
Bot: "Шаг 2/2 — Город:"
  [Москва] [Краснодар] [Санкт-Петербург] [✏️ Другой]

User: [✏️ Другой] → state = AwaitCityText
User: "Екате"
Bot: "Подходящие города:"
  [Екатеринбург] [Екатериновка] [💾 Сохранить "Екате"]

User: [Екатеринбург]
Bot: "✅ Зарегистрирован! Haval H7 — 2.0T DCT Elite, Екатеринбург
  [✏️ Изменить] [📊 Статистика]"

Bot (в исходной группе): "Иван (@u) зарегистрировался — 2.0T DCT Elite, Екатеринбург 🚗"
```

Если пользователь уже зарегистрирован в этом чате:
```
Bot: "Ты уже зарегистрирован: 2.0T DCT Elite, Екатеринбург ✅
  [✏️ Обновить данные] [📊 Статистика]"
```

### В личке: профиль `/me`

```
Bot: "🚗 Твои автомобили:

1. Haval H7 — 2.0T DCT Elite, Екатеринбург
   [✏️ Комплектация] [✏️ Город] [🗑 Удалить]

2. Haval F7 — 1.5T CVT Comfort, Москва
   [✏️ Комплектация] [✏️ Город] [🗑 Удалить]"
```

Удаление с подтверждением:
```
"Удалить Haval H7 из профиля? Ты будешь убран из статистики."
[✅ Да, удалить] [❌ Отмена]
```

### В личке: панель admin `/admin`

```
Bot: "Твои группы:"
  [🚗 Haval H7 Owners RU] [🚗 Haval H7 Russia]
  (показываются только чаты из таблицы chats, где user is admin через getChatMember)

Admin: [🚗 Haval H7 Owners RU]
Bot: "Haval H7 Owners RU
  [📋 Начать перекличку] [⏹ Завершить перекличку]
  [⚙️ Комплектации] [📊 Статистика]"

[📋 Начать перекличку]:
  Bot: "Перекличка запущена! Сообщение закреплено в группе ✅"
  (в группе появляется закреплённое: "📋 Перекличка Haval H7! [🚗 /checkin для регистрации]")

[⚙️ Комплектации]:
  Bot: "Комплектации Haval H7:
    • 1.5T CVT Comfort
    • 2.0T DCT Elite
    [+ Добавить] [🗑 Удалить]"
```

### Статистика `/stats`

```
Bot: "📊 Haval H7 — 247 владельцев

По городам:
🏙 Москва — 89
🏙 Краснодар — 34
🏙 Санкт-Петербург — 28
...ещё 24 города

По комплектациям:
2.0T DCT Elite — 102 (41%)
1.5T CVT Comfort — 67 (27%)

[📄 Все города]"
```

В группе фильтрует по `car_model_id` этого чата. В личке с несколькими авто предлагает выбрать модель.

---

## Первоначальная настройка бота (онбординг)

### 1. Создание бота через @BotFather

```
/newbot
  → Имя: Car Club Survey Bot
  → Username: car_club_survey_bot   (получаем BOT_TOKEN)

/setprivacy → Disable
  (бот должен видеть все сообщения в группе, чтобы ловить /checkin и /setup)

/setcommands →
  setup - Привязать чат к модели авто (только для администраторов)
  checkin - Зарегистрировать свой автомобиль
  stats - Статистика владельцев
  admin - Управление (только для администраторов)
  me - Мой профиль
```

> **Важно**: команды `/admin`, `/me`, `/stats` работают только в личке с ботом. Если их вызвать в группе, бот либо игнорирует, либо отвечает ссылкой в личку.

### 2. Права бота в группе

При добавлении бота в группу администратор должен выдать права:
- **Delete messages** — чтобы бот удалял сообщение `/checkin` через 30 сек
- **Pin messages** — чтобы бот закреплял сообщение о перекличке

Без этих прав бот работает, но:
- Сообщение `/checkin` останется в чате (не будет удалено)
- Бот не сможет закрепить объявление о перекличке

### 3. Последовательность запуска

```
1. Запустить бинарь с BOT_TOKEN и настройками БД
2. Добавить бота в группу авто-клуба
3. Выдать боту права Delete messages + Pin messages
4. Администратор пишет /setup в группе
5. Переходит в личку → выбирает/создаёт модель авто
6. Чат настроен — участники могут использовать /checkin
```

### 4. Обработка события добавления бота в чат (`OnBotAdded`)

Когда бот добавляется в группу, он отправляет приветственное сообщение:

```
Bot (в группе): "Привет! Я бот для переклички владельцев авто 🚗
  Администратор, выполни /setup для привязки этого чата к модели.
  После настройки участники смогут регистрироваться командой /checkin."
```

Реализация: в `UpdateRouter` обрабатываем `message.new_chat_members` — если среди добавленных есть бот (id совпадает с `botInfo.id`), отправляем приветствие.

```kotlin
// TelegramModels.kt — добавить поле в TgMessage:
@SerialName("new_chat_members") val newChatMembers: List<TgUser>? = null

// UpdateRouter:
msg.newChatMembers?.any { it.id == ctx.botId }
    ?.let { ctx.setup.handleBotAdded(msg) }
```

---

## Edge cases

| Ситуация | Поведение |
|---|---|
| Чат не настроен | Любая команда в группе (кроме /setup): "Чат не настроен. Используй /setup" |
| `/checkin` в ненастроенном чате | "Чат не настроен, обратись к администратору" |
| Admin `/admin` в личке, нет чатов | "Ты не являешься администратором ни одного настроенного чата" |
| Активная перекличка уже есть | `/admin → rollcall`: "Перекличка уже активна. [Завершить и начать новую] [Отмена]" |
| Сообщение бота в группе после /checkin | Удаляется через 30 сек (deleteMessage) чтобы не засорять |

---

## Конфигурация (Config.kt)

```kotlin
data class Config(
    val botToken: String  = env("BOT_TOKEN"),
    val botUsername: String = env("BOT_USERNAME"),  // для deep-link URL
    val dbDriver: String  = env("DB_DRIVER", "sqlite"),
    val dbUrl: String     = env("DB_URL", "sqlite://bot.db"),
    val dbUsername: String = env("DB_USERNAME", ""),
    val dbPassword: String = env("DB_PASSWORD", ""),
    val pollTimeout: Int  = env("POLL_TIMEOUT", "30").toInt()
)
```

---

## Main.kt

```kotlin
fun main() = runBlocking {
    val config = Config()
    val db = createDatabase(config)
    db.migrate(path = "./db/migrations").getOrThrow()
    val tg = TelegramClient(config.botToken)
    val ctx = BotContext(db, tg, config)
    LongPoller(tg, UpdateRouter(ctx), config.pollTimeout).run()
}
```

---

## Документация

### README.md — содержание

- Описание проекта и назначение бота
- Стек (Kotlin Native, Ktor, sqlx4k, PostgreSQL/SQLite)
- Быстрый старт: сборка и запуск
- Переменные окружения (таблица: BOT_TOKEN, BOT_USERNAME, DB_DRIVER, DB_URL, DB_USERNAME, DB_PASSWORD)
- Первоначальная настройка в группе (BotFather → /setup → /checkin)
- Команды бота (для пользователей и для admin)

### AGENTS.md — содержание

Инструкции для AI-агентов, работающих с этим репозиторием:
- Архитектурные решения: почему Kotlin Native, почему sqlx4k без KSP
- Соглашения: структура пакетов, именование хендлеров и RowMapper
- Как добавить новую команду (чеклист: handler → router → keyboards если нужно)
- Как добавить новый тип БД (реализовать `QueryExecutor`, добавить в `createDatabase`)
- Как добавить новую миграцию (файл `V00N__description.sql` в `resources/db/migrations/`)
- Ограничения: state machine in-memory (не шарится между инстансами), одна БД

### docs/PLAN.md

Копия текущего плана (этого файла) — точка отсчёта для истории решений.

---

## Порядок реализации

1. `docs/PLAN.md` — копия плана
2. `settings.gradle.kts` + `build.gradle.kts` + `gradle/libs.versions.toml`
3. `config/Config.kt`
4. `db/Database.kt` + `resources/db/migrations/V001__init.sql`
5. `telegram/TelegramModels.kt`
6. `telegram/TelegramClient.kt`
7. `telegram/LongPoller.kt`
8. `repo/` — все репозитории с RowMapper
9. `bot/StateManager.kt` + `bot/BotContext.kt` + `bot/Keyboards.kt`
10. `bot/handlers/SetupHandler.kt` + `bot/handlers/CheckinHandler.kt`
11. `bot/handlers/SurveyHandler.kt`
12. `bot/handlers/AdminHandler.kt`
13. `bot/handlers/ProfileHandler.kt` + `bot/handlers/StatsHandler.kt`
14. `telegram/UpdateRouter.kt`
15. `Main.kt`
16. `README.md` + `AGENTS.md`

---

## Проверка

```bash
./gradlew linkReleaseExecutableLinuxX64

BOT_TOKEN=xxx BOT_USERNAME=MyBot \
  DB_DRIVER=sqlite DB_URL=sqlite://bot.db \
  ./build/bin/linuxX64/releaseExecutable/car-survey-tg-bot.kexe
```
