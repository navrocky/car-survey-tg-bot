# Car Survey Telegram Bot

Телеграм-бот для авто-клубов: проводит перекличку владельцев, собирает статистику (модель, комплектация, город). Статистика общая между всеми чатами одной модели.

## Стек

- **Kotlin Native** (linuxX64, macosArm64)
- **Ktor** — HTTP client (Curl engine) для Telegram Bot API
- **Kotlinx serialization** — сериализация JSON
- **sqlx4k** — асинхронный SQL driver (Rust FFI), поддержка PostgreSQL и SQLite

## Быстрый старт

### Сборка

```bash
./gradlew linkReleaseExecutableLinuxX64
# Бинарь: build/bin/linuxX64/releaseExecutable/car-survey-tg-bot.kexe
```

### Запуск (SQLite, для разработки)

```bash
BOT_TOKEN=<token> BOT_USERNAME=<username_без_@> \
  ./car-survey-tg-bot.kexe
```

### Запуск (PostgreSQL, для продакшна)

```bash
BOT_TOKEN=<token> BOT_USERNAME=<username_без_@> \
  DB_DRIVER=postgres \
  DB_URL=postgresql://localhost:5432/botdb \
  DB_USERNAME=botuser \
  DB_PASSWORD=secret \
  ./car-survey-tg-bot.kexe
```

Бинарь должен запускаться из директории, где рядом лежит папка `db/`:

```
car-survey-tg-bot.kexe
db/
  migrations/
    sqlite/   ← для SQLite
    postgres/ ← для PostgreSQL
```

## Переменные окружения

| Переменная    | Обязательна | По умолчанию         | Описание                            |
|---------------|-------------|----------------------|-------------------------------------|
| `BOT_TOKEN`   | да          | —                    | Токен бота от @BotFather            |
| `BOT_USERNAME`| да          | —                    | Username бота без @                 |
| `DB_DRIVER`   | нет         | `sqlite`             | `sqlite` или `postgres`             |
| `DB_URL`      | нет         | `sqlite://bot.db`    | URL подключения к БД                |
| `DB_USERNAME` | нет         | —                    | Имя пользователя (только postgres)  |
| `DB_PASSWORD` | нет         | —                    | Пароль (только postgres)            |
| `POLL_TIMEOUT`| нет         | `30`                 | Timeout long polling в секундах     |

## Первоначальная настройка

### 1. Создать бота через @BotFather

```
/newbot → получить BOT_TOKEN
/setprivacy → Disable   (бот должен видеть все сообщения)
/setcommands →
  setup - Настроить чат (для администраторов)
  checkin - Зарегистрировать свой автомобиль
  stats - Статистика владельцев
  admin - Управление (для администраторов)
  me - Мой профиль
```

### 2. Добавить бота в группу

Выдать боту права:
- **Delete messages** — удалять сообщение `/checkin` через 30 сек
- **Pin messages** — закреплять объявление о перекличке

### 3. Настроить чат

1. Запустить бинарь
2. Добавить бота в группу
3. Администратор пишет `/setup` в группе → переходит в личку → выбирает/создаёт модель
4. После настройки участники могут вводить `/checkin`

## Команды бота

### В группе

| Команда    | Кто         | Описание                                              |
|------------|-------------|-------------------------------------------------------|
| `/setup`   | Admin       | Привязать чат к модели авто (открывает диалог в личке)|
| `/checkin` | Все         | Зарегистрировать свой авто (переход в личку)          |
| `/stats`   | Все         | Статистика по модели этого чата                       |

### В личке с ботом

| Команда    | Кто         | Описание                                              |
|------------|-------------|-------------------------------------------------------|
| `/start`   | Все         | Точка входа для deep-link регистрации                 |
| `/me`      | Все         | Профиль: список авто, редактирование, удаление        |
| `/stats`   | Все         | Статистика (выбрать модель если несколько авто)       |
| `/admin`   | Admin       | Панель управления: перекличка, комплектации           |
