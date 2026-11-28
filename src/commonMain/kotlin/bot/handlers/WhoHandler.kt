package bot.handlers

import bot.BotContext
import bot.Strings
import dev.shivathapaa.logger.api.LoggerFactory
import repo.Chat
import repo.Owner
import telegram.TgMessage
import telegram.TgUser
import telegram.isFromAnonymousAdmin
import telegram.topicId

private val usernameArgument = Regex("@[A-Za-z0-9_]+")
private val whitespace = Regex("\\s+")

// /who — машина участника (модель группы), комплектация и город. Доступна всем, ответ видит только спросивший
class WhoHandler(private val ctx: BotContext) {
    private val logger = LoggerFactory.get("WhoHandler")

    // Про кого спрашивают
    private sealed interface Target {
        data object Self : Target
        data class User(val user: TgUser) : Target
        data class Username(val username: String) : Target
        data object Unidentified : Target // бот, анонимный админ или канал
        data object BadArgument : Target
    }

    suspend fun handleWho(msg: TgMessage) {
        val chat = ctx.chatRepo.findById(msg.chat.id)
        if (chat == null) {
            val s = ctx.stringsFor(null)
            if (ctx.replyEphemeral(msg, s.chatNotConfiguredGroup)) return
            ctx.tg.sendMessage(chatId = msg.chat.id, text = s.chatNotConfiguredGroup, threadId = msg.topicId())
            return
        }
        val sender = msg.from ?: return
        val s = ctx.stringsFor(sender.languageCode ?: chat.lang)
        val target = targetOf(msg)
        logger.debug { "<2170ed41> Who requested chat=${chat.id} user=${sender.id} target=$target" }
        ctx.privateReply.send(msg, chat, sender, answer(chat, msg, target, s))
    }

    // Явно указанный в команде человек важнее того, на чьё сообщение ответили
    private fun targetOf(msg: TgMessage): Target {
        // Упоминание пользователя без username приходит вместе с самим пользователем
        msg.entities?.firstNotNullOfOrNull { e -> e.user?.takeIf { e.type == "text_mention" } }
            ?.let { return targetOf(it) }

        val argument = msg.text?.trim()?.split(whitespace, limit = 2)?.getOrNull(1)
        if (argument != null) {
            return if (usernameArgument.matches(argument)) Target.Username(argument.removePrefix("@"))
            else Target.BadArgument
        }

        // В форум-теме обычное сообщение приходит как ответ на сообщение о создании темы
        val reply = msg.replyToMessage
            ?.takeUnless { msg.isTopicMessage && it.messageId == msg.messageThreadId }
            ?: return Target.Self
        val author = reply.from?.takeIf { reply.senderChat == null } ?: return Target.Unidentified
        return targetOf(author)
    }

    private fun targetOf(user: TgUser): Target = if (user.isBot) Target.Unidentified else Target.User(user)

    private suspend fun answer(chat: Chat, msg: TgMessage, target: Target, s: Strings): String {
        // У анонимного админа нет «своих» данных: от его имени пишет бот Telegram
        val self = msg.from?.takeUnless { msg.isFromAnonymousAdmin() }
        return when (target) {
            Target.BadArgument -> s.whoUsage
            Target.Unidentified -> s.whoUnknownUser
            is Target.User -> card(chat, ownerOf(target.user.id, chat), target.user.displayName, target.user.username, s)
            is Target.Username -> {
                val owner = ctx.ownerRepo.findByUsernameAndModel(target.username, chat.carModelId)
                card(chat, owner, owner?.displayName, owner?.username ?: target.username, s)
            }
            Target.Self ->
                if (self == null) s.whoUsage
                else card(chat, ownerOf(self.id, chat), self.displayName, self.username, s) + "\n\n" + s.whoUsage
        }
    }

    private suspend fun ownerOf(userId: Long, chat: Chat): Owner? =
        ctx.ownerRepo.findByUserAndModel(userId, chat.carModelId)

    private suspend fun card(chat: Chat, owner: Owner?, displayName: String?, username: String?, s: Strings): String {
        val name = listOfNotNull(
            displayName?.takeIf { it.isNotBlank() },
            username?.takeIf { it.isNotBlank() }?.let { "@$it" },
        ).joinToString(" ").ifEmpty { "?" }
        val model = ctx.carModelRepo.findById(chat.carModelId)?.name ?: "?"
        if (owner == null) return s.whoNotRegistered(name, model)
        val mod = owner.modificationId?.let { ctx.modRepo.findById(it) }?.name ?: "?"
        val city = owner.cityId?.let { ctx.cityRepo.findById(it) }?.name ?: "?"
        return s.whoInfo(name, model, mod, city)
    }
}
