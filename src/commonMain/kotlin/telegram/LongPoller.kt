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
        logger.info { "<8a2f0c51> Long polling started (timeout=${timeout}s)" }
        while (true) {
            val updates = try {
                tg.getUpdates(offset = offset, timeout = timeout)
            } catch (e: TelegramApiException) {
                if (e.message?.contains("Conflict:") == true) {
                    logger.warn { "<4b9e6d23> getUpdates conflict (previous session still active), retrying in 3s…" }
                } else {
                    logger.error { "<f2a85c70> getUpdates API error: ${e.message}" }
                }
                delay(3_000.milliseconds)
                continue
            } catch (e: Exception) {
                logger.error(throwable = e) { "<3c1d9e47> getUpdates network error: ${e.message}" }
                delay(3_000.milliseconds)
                continue
            }
            for (update in updates) {
                try {
                    onUpdate(update)
                } catch (e: Exception) {
                    logger.error(throwable = e) { "<6e0b4f82> Update #${update.updateId} handler error: ${e.message}" }
                }
                offset = update.updateId + 1
            }
        }
    }
}
