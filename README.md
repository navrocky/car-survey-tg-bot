# Car Survey Telegram Bot

A Telegram bot for car clubs: runs owner roll calls, collects statistics (model, trim, city). Statistics are shared across all chats for the same car model.

## Stack

- **Kotlin Native** (linuxX64, macosArm64)
- **Ktor** — HTTP client (Curl engine) for Telegram Bot API
- **Kotlinx serialization** — JSON serialization
- **sqlx4k** — async SQL driver (Rust FFI), supports PostgreSQL and SQLite

## Quick Start

### Build

```bash
./gradlew linkReleaseExecutableLinuxX64
# Binary: build/bin/linuxX64/releaseExecutable/car-survey-tg-bot.kexe
```

### Run (SQLite, for development)

```bash
BOT_TOKEN=<token> BOT_USERNAME=<username_without_@> \
  ./car-survey-tg-bot.kexe
```

### Run (PostgreSQL, for production)

```bash
BOT_TOKEN=<token> BOT_USERNAME=<username_without_@> \
  DB_DRIVER=postgres \
  DB_URL=postgresql://localhost:5432/botdb \
  DB_USERNAME=botuser \
  DB_PASSWORD=secret \
  SUPERADMIN_IDS=<your_telegram_id> \
  ./car-survey-tg-bot.kexe
```

The SQLite database file (`bot.db`) is created in the working directory by default. Migrations run automatically on startup.

### Run with Docker

```bash
docker run -d --restart unless-stopped \
  -e BOT_TOKEN=<token> -e BOT_USERNAME=<username_without_@> \
  -e DB_DRIVER=postgres \
  -e DB_URL=postgresql://<db_host>:5432/botdb \
  -e DB_USERNAME=botuser -e DB_PASSWORD=secret \
  <dockerhub_username>/car-survey-tg-bot:latest
```

On a fatal error (e.g. the database or Telegram is unreachable at startup) the bot exits with code 1, so keep a restart policy.

## Environment Variables

| Variable      | Required | Default           | Description                              |
|---------------|----------|-------------------|------------------------------------------|
| `BOT_TOKEN`   | yes      | —                 | Bot token from @BotFather                |
| `BOT_USERNAME`| yes      | —                 | Bot username without @                   |
| `DB_DRIVER`   | no       | `sqlite`          | `sqlite` or `postgres`                   |
| `DB_URL`      | no       | `sqlite://bot.db` | Database connection URL                  |
| `DB_USERNAME` | no       | —                 | Username (PostgreSQL only)               |
| `DB_PASSWORD` | no       | —                 | Password (PostgreSQL only)               |
| `POLL_TIMEOUT`| no       | `30`              | Long polling timeout in seconds          |
| `MSG_DELETE_DELAY_SEC`| no | `30`           | Delay before auto-deleting group messages (e.g. `/setup`, `/checkin`) if the user doesn't open the private chat |
| `SUPERADMIN_IDS`| no    | —                 | Comma-separated Telegram user IDs with superadmin rights (e.g. `123456789,987654321`). Superadmins can rename/delete any entity regardless of usage, and manage the global city list. See [how to find your ID](#finding-your-telegram-user-id). |
| `LOG_LEVEL`   | no       | `INFO`            | Log verbosity: `DEBUG`, `INFO`, `WARN`, `ERROR`. Use `DEBUG` for development, `INFO` or `WARN` for production. |

## Finding Your Telegram User ID

To set yourself as superadmin, you need your numeric Telegram user ID (not username):

1. Open Telegram and start a chat with [@userinfobot](https://t.me/userinfobot)
2. Send any message — the bot replies with your ID, e.g. `Id: 123456789`
3. Use that number in `SUPERADMIN_IDS`

Multiple superadmins: `SUPERADMIN_IDS=123456789,987654321`

## Initial Setup

### 1. Create a bot via @BotFather

```
/newbot → get BOT_TOKEN
/setprivacy → Disable   (the bot must see all messages)
```

There is no need for `/setcommands`: on startup the bot sets the command menus itself with `setMyCommands`, so that everyone sees only what they can use (rights are still checked on execution):

| Where | Who | Menu |
|-------|-----|------|
| group | members | `/checkin`, `/who`, `/city`, `/stats` |
| group | group administrators | `/setup`, `/checkin`, `/who`, `/city`, `/stats` |
| private chat | everyone | `/me`, `/stats` |
| private chat | superadmins; group administrators after `/setup` or `/admin` | `/me`, `/stats`, `/admin` |

Group commands are [ephemeral](https://core.telegram.org/bots/api#ephemeral-messages-and-commands): the command and the bot's reply are visible only to the sender, administrators included, so nothing has to be deleted and no administrator rights are needed. A hidden command is never answered publicly: if the ephemeral reply fails, the bot sends nothing and logs a warning.

A command that arrives as a regular message is answered the regular way:
- `/setup`, `/checkin` — a reply in the group, removed later if the user doesn't open the private chat
- `/stats` — an administrator's result is posted to the group and stays; other members get it in private
- `/who`, `/city` — in private; an anonymous administrator gets a temporary reply in the group

Roll calls are visible to everyone.

### 2. Add the bot to a group

The bot does not need to be an administrator: it checks who the group admins are with `getChatAdministrators`. These permissions are optional:
- **Delete messages** — to delete users' commands (`/setup`, `/checkin`, `/who`, `/city`, `/stats`); the bot always deletes its own messages regardless of this permission
- **Pin messages** — to pin the roll call announcement; without it the roll call is posted but not pinned

Without administrator rights Telegram does not guarantee `getChatMember` for other users. If it fails, a check-in still counts for the group, but group statistics in a private chat are shown only to admins and to members who checked in there.

### 3. Configure the chat

1. Run the binary
2. Add the bot to the group
3. An administrator types `/setup` in the group → goes to private chat → selects/creates a model
4. After setup, members can use `/checkin`

Only group administrators (or `SUPERADMIN_IDS`) can run `/setup`; the rights are checked both in the group and again in the private chat.

**Statistics:** a group view shows the owners who checked in from this group and all owners of the car model (only the former when they are the same). One person can `/checkin` in several groups: they count in each of them, but only once overall.

**Members by city:** statistics shown in a group have a "City" button: choose a city to see which of the group's members are from there (name, username and trim). Only the person who tapped sees the list. `/city` does the same.

**Groups with topics (forum):** the bot replies to `/setup`, `/checkin`, `/who`, `/city` and `/stats` in the topic where the command was sent. Roll calls are posted to the topic where `/setup` was last run (run it in General to post roll calls there).

## Bot Commands

### In a group

| Command    | Who         | Description                                                 |
|------------|-------------|-------------------------------------------------------------|
| `/setup`   | Admin       | Link chat to a car model (opens dialog in private chat)     |
| `/checkin` | Everyone    | Register your car (redirects to private chat)               |
| `/who`     | Everyone    | A member's car, trim and city, visible only to the sender: reply to their message or `/who @username`; without either — your own |
| `/city`    | Everyone    | Members of this group from a city, visible only to the sender: `/city <name>`, or choose from buttons |
| `/stats`   | Everyone    | Statistics, visible only to the sender (sent as a regular message: an administrator posts it to the group, others get it in private) |

### In private chat with the bot

| Command    | Who         | Description                                                 |
|------------|-------------|-------------------------------------------------------------|
| `/start`   | Everyone    | Entry point for deep-link registration                      |
| `/me`      | Everyone    | Profile: list of cars, edit, delete                         |
| `/stats`   | Everyone    | Statistics (select model if multiple cars registered), with a button per group |
| `/admin`   | Admin       | Control panel: roll calls, car models, modifications, cities (cities — superadmin only) |
