package telegram

import kotlinx.coroutines.delay

class LongPoller(
    private val tg: TelegramClient,
    private val onUpdate: suspend (TgUpdate) -> Unit,
    private val timeout: Int = 30,
) {
    suspend fun run() {
        var offset: Long? = null
        println("Long polling started (timeout=${timeout}s)")
        while (true) {
            val updates = try {
                tg.getUpdates(offset = offset, timeout = timeout)
            } catch (e: Exception) {
                println("getUpdates error: ${e.message}")
                delay(3_000)
                continue
            }
            for (update in updates) {
                try {
                    onUpdate(update)
                } catch (e: Exception) {
                    println("Update #${update.updateId} handler error: ${e.message}")
                }
                offset = update.updateId + 1
            }
        }
    }
}
