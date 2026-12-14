package com.dwyanelin.dwyanebot.data

import com.dwyanelin.dwyanebot.domain.model.WebhookShortcut
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class WebhookExecutionResult(
    val succeeded: Boolean,
    val message: String
)

object WebhookClient {

    suspend fun fireWebhook(
        shortcut: WebhookShortcut,
        rawTranscript: String
    ): WebhookExecutionResult = withContext(Dispatchers.IO) {
        val targetUrl = shortcut.url.trim()
        if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) {
            return@withContext WebhookExecutionResult(false, "Webhook 網址格式無效")
        }

        runCatching {
            val method = shortcut.httpMethod.trim().uppercase().ifEmpty { "POST" }
            val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 6_000
                readTimeout = 8_000
                if (shortcut.bearerToken.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${shortcut.bearerToken.trim()}")
                }
                if (method != "GET") {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }

            if (method != "GET") {
                val escapedTranscript = rawTranscript.replace("\"", "\\\"")
                val body = if (shortcut.jsonBody.isNotBlank()) {
                    shortcut.jsonBody.replace("{{command}}", escapedTranscript)
                } else {
                    """{"trigger":"${shortcut.triggerPhrase}","command":"$escapedTranscript"}"""
                }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }

            val code = conn.responseCode
            if (code in 200..299) {
                WebhookExecutionResult(true, "已觸發智慧捷徑「${shortcut.triggerPhrase}」")
            } else {
                WebhookExecutionResult(false, "Webhook 回應 HTTP $code")
            }
        }.getOrElse {
            WebhookExecutionResult(false, "無法連線至 Webhook 端點，請確認網址與網路")
        }
    }
}
