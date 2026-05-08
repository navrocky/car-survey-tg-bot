package telegram

import dev.shivathapaa.logger.api.LoggerFactory
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

class LongPoller(
    private val tg: TelegramClient,
    private val onUpdate: suspend (TgUpdate) -> Unit,
    private val timeout: Int = 30,
) {
    private val logger = LoggerFactory.get("LongPoller")

    suspend fun run() {
        var offset: Long? = null
        logger.info { "Long polling started (timeout=${timeout}s)" }
        while (true) {
            val updates = try {
                tg.getUpdates(offset = offset, timeout = timeout)
            } catch (e: Exception) {
                logger.error(throwable = e) { "getUpdates error: ${e.message}" }
                delay(3_000.milliseconds)
                continue
            }
            for (update in updates) {
                try {
                    onUpdate(update)
                } catch (e: Exception) {
                    logger.error(throwable = e) { "Update #${update.updateId} handler error: ${e.message}" }
                }
                offset = update.updateId + 1
            }
        }
    }
}
