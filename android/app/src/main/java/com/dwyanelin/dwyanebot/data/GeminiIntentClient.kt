package com.dwyanelin.dwyanebot.data

import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.model.SafetyRiskLevel
import com.dwyanelin.dwyanebot.domain.model.UiAutomationTask
import com.dwyanelin.dwyanebot.domain.nlu.AppAliasCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

object GeminiIntentClient {

    val supportedModels: List<Pair<String, String>> = listOf(
        "gemini-3.8-flash" to "Gemini 3.8 Flash（推薦：最新世代極速音訊直解）",
        "gemini-4-hydrogen" to "Gemini 4 Hydrogen（最新日常智慧與代理推理）",
        "gemini-4-carbon" to "Gemini 4 Carbon（前沿全能平衡旗艦）",
        "gemini-4-neon" to "Gemini 4 Neon（頂規深度推理，付費方案）",
        "gemini-2.5-flash" to "Gemini 2.5 Flash（經典省額度相容版）"
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Serializable
    data class GeminiIntentPayload(
        val actionType: String,
        val targetAppName: String? = null,
        val targetPackage: String? = null,
        val query: String? = null,
        val recipient: String? = null,
        val messageBody: String? = null,
        val hour: Int? = null,
        val minute: Int? = null,
        val durationSeconds: Int? = null,
        val spokenReply: String = "好的，馬上執行",
        val riskLevel: String = "SAFE"
    )

    suspend fun resolveWithGemini(
        transcript: String,
        apiKey: String,
        model: String,
        installedApps: List<InstalledAppInfo>
    ): ParsedCommand? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext null
        runCatching {
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val appHints = AppAliasCatalog.mergeCatalogWithInstalled(installedApps)
                .take(35)
                .joinToString(", ") { "${it.appName}(${it.packageName})" }

            val requestBody = buildRequestJson(transcript, appHints)
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5_000
                readTimeout = 6_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }

            conn.outputStream.use { out ->
                out.write(requestBody.toByteArray(Charsets.UTF_8))
            }

            if (conn.responseCode !in 200..299) {
                return@withContext null
            }

            val rawResponse = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseGeminiHttpResponse(rawResponse, transcript, installedApps)
        }.getOrNull()
    }

    suspend fun transcribeAudioWav(
        wavBytes: ByteArray,
        apiKey: String,
        model: String
    ): String? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || wavBytes.size <= 44) return@withContext null
        runCatching {
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val audioB64 = Base64.getEncoder().encodeToString(wavBytes)
            val requestBody = buildAudioTranscribeJson(audioB64)

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5_000
                readTimeout = 8_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }

            conn.outputStream.use { out ->
                out.write(requestBody.toByteArray(Charsets.UTF_8))
            }

            if (conn.responseCode !in 200..299) {
                return@withContext null
            }

            val rawResponse = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parsePlainTextResponse(rawResponse)
        }.getOrNull()
    }

    fun parsePlainTextResponse(rawResponseJson: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawResponseJson).jsonObject
            val text = root["candidates"]
                ?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")
                ?.jsonObject?.get("parts")
                ?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("text")
                ?.jsonPrimitive?.content
                ?.trim()
                .orEmpty()
            if (text.isEmpty() || text.equals("NONE", ignoreCase = true)) null else text
        }.getOrNull()
    }

    private fun buildAudioTranscribeJson(base64Wav: String): String {
        val instruction =
            "Transcribe the user's spoken Traditional Chinese (Taiwan) or English voice command verbatim. " +
                "Do not add explanations or punctuation explanations. " +
                "If the clip contains only background music, road noise, or no clear human command, output exactly NONE."

        val root = buildJsonObject {
            put(
                "contents",
                JsonArray(
                    listOf(
                        JsonObject(
                            mapOf(
                                "parts" to JsonArray(
                                    listOf(
                                        JsonObject(mapOf("text" to JsonPrimitive(instruction))),
                                        JsonObject(
                                            mapOf(
                                                "inlineData" to JsonObject(
                                                    mapOf(
                                                        "mimeType" to JsonPrimitive("audio/wav"),
                                                        "data" to JsonPrimitive(base64Wav)
                                                    )
                                                )
                                            )
                                        )
                                    )
                                )
                            )
                        )
                    )
                )
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("temperature", 0.0)
                    put("maxOutputTokens", 80)
                }
            )
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }

    fun parseGeminiHttpResponse(
        rawResponseJson: String,
        originalTranscript: String,
        installedApps: List<InstalledAppInfo> = emptyList(),
        nowEpochMs: Long = System.currentTimeMillis()
    ): ParsedCommand? {
        return runCatching {
            val root = json.parseToJsonElement(rawResponseJson).jsonObject
            val candidateText = root["candidates"]
                ?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")
                ?.jsonObject?.get("parts")
                ?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("text")
                ?.jsonPrimitive?.content
                ?: return null

            val cleanJson = candidateText
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val payload = json.decodeFromString<GeminiIntentPayload>(cleanJson)
            val action = runCatching {
                CommandActionType.valueOf(payload.actionType.uppercase())
            }.getOrDefault(CommandActionType.WEB_SEARCH)

            val matchedApp = payload.targetAppName?.let {
                AppAliasCatalog.findBestMatch(it, installedApps)
            }
            val resolvedPkg = payload.targetPackage ?: matchedApp?.packageName
            val risk = if (
                payload.riskLevel.uppercase() == "CONFIRM_REQUIRED" ||
                action == CommandActionType.CALL_PHONE ||
                action == CommandActionType.SEND_MESSAGE
            ) {
                SafetyRiskLevel.CONFIRM_REQUIRED
            } else {
                SafetyRiskLevel.SAFE
            }

            val uiTask = if (action == CommandActionType.OPEN_APP &&
                resolvedPkg != null && !payload.query.isNullOrBlank()
            ) {
                UiAutomationTask(
                    targetPackage = resolvedPkg,
                    searchQuery = payload.query,
                    autoSubmit = false,
                    expiresAtEpochMs = nowEpochMs + 8_000L
                )
            } else {
                null
            }

            ParsedCommand(
                actionType = action,
                rawTranscript = originalTranscript,
                cleanedCommand = originalTranscript,
                targetAppName = payload.targetAppName ?: matchedApp?.appName,
                targetPackage = resolvedPkg,
                query = payload.query,
                recipient = payload.recipient,
                messageBody = payload.messageBody,
                hour = payload.hour,
                minute = payload.minute,
                durationSeconds = payload.durationSeconds,
                spokenReply = payload.spokenReply,
                confidence = 0.95,
                riskLevel = risk,
                sourceEngine = "GEMINI_AI",
                uiAutomationTask = uiTask
            )
        }.getOrNull()
    }

    private fun buildRequestJson(transcript: String, appHints: String): String {
        val systemInstruction = """
            You are Dwyane Bot's Android intent parser. Return ONLY raw JSON matching:
            {
              "actionType": "NAVIGATE|MEDIA_SEARCH|SET_TIMER|SET_ALARM|OPEN_APP|SEND_MESSAGE|CALL_PHONE|WEB_SEARCH|ASK_AI|OPEN_CAMERA|SYSTEM_SETTINGS",
              "targetAppName": "string or null",
              "targetPackage": "Android package name or null",
              "query": "search query / destination / timer label or null",
              "recipient": "person or phone number or null",
              "messageBody": "message text or null",
              "hour": 0-23 or null,
              "minute": 0-59 or null,
              "durationSeconds": integer seconds or null,
              "spokenReply": "concise Traditional Chinese confirmation",
              "riskLevel": "SAFE|CONFIRM_REQUIRED"
            }
            Known apps on phone: $appHints
            User command: $transcript
        """.trimIndent()

        val root = buildJsonObject {
            put(
                "contents",
                JsonArray(
                    listOf(
                        JsonObject(
                            mapOf(
                                "parts" to JsonArray(
                                    listOf(JsonObject(mapOf("text" to JsonPrimitive(systemInstruction))))
                                )
                            )
                        )
                    )
                )
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                }
            )
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }
}
