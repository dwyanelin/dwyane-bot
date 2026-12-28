package com.dwyanelin.dwyanebot.data

import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.model.SafetyRiskLevel
import com.dwyanelin.dwyanebot.domain.model.UiAutomationTask
import com.dwyanelin.dwyanebot.domain.nlu.AppAliasCatalog
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

sealed class AudioTranscriptionResult {
    data class Success(val transcript: String, val usedModel: String) : AudioTranscriptionResult()
    data class NoiseIgnored(val usedModel: String) : AudioTranscriptionResult()
    data class Failure(val reason: String) : AudioTranscriptionResult()
}

data class ApiKeyValidationResult(
    val isValid: Boolean,
    val message: String
)

object GeminiIntentClient {

    const val PRIMARY_AUDIO_MODEL = "gemini-transcribe-1"
    const val FALLBACK_AUDIO_MODEL = "gemini-3.5-transcribe"
    private const val DEFAULT_TEXT_NLU_MODEL = "gemini-3.5-flash-lite"

    val supportedModels: List<Pair<String, String>> = listOf(
        PRIMARY_AUDIO_MODEL to "Gemini Transcribe 1（官方推薦主力語音：實測 1.0 秒最穩）",
        FALLBACK_AUDIO_MODEL to "Gemini 3.5 Transcribe（官方上一代語音備援：實測 1.0 秒）",
        "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite（輕量通用模型）",
        "gemini-4-hydrogen" to "Gemini 4 Hydrogen（最新日常智慧與代理推理）"
    )

    fun resolveAudioModelPair(preferredModel: String): List<String> {
        val primary = preferredModel.trim().ifEmpty { PRIMARY_AUDIO_MODEL }
        val fallback = if (primary == FALLBACK_AUDIO_MODEL) {
            PRIMARY_AUDIO_MODEL
        } else {
            FALLBACK_AUDIO_MODEL
        }
        return listOf(primary, fallback)
    }

    fun resolveTextNluModels(preferredModel: String): List<String> {
        val trimmed = preferredModel.trim()
        if (trimmed.isEmpty() || trimmed.contains("transcribe", ignoreCase = true)) {
            return listOf(DEFAULT_TEXT_NLU_MODEL, "gemini-4-hydrogen")
        }
        return listOf(trimmed, DEFAULT_TEXT_NLU_MODEL).distinct()
    }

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

    fun maskApiKey(rawKey: String): String {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.length <= 10) return "••••••••"
        return "${trimmed.take(6)}••••••••${trimmed.takeLast(4)}"
    }

    suspend fun validateApiKey(apiKey: String): ApiKeyValidationResult = withContext(
        Dispatchers.IO
    ) {
        val trimmed = apiKey.trim()
        if (trimmed.length < 16) {
            return@withContext ApiKeyValidationResult(false, "金鑰格式不完整，請確認已完整複製")
        }
        runCatching {
            val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$trimmed&pageSize=1"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
            }
            when (conn.responseCode) {
                in 200..299 -> ApiKeyValidationResult(true, "API 金鑰驗證成功，已啟用零打斷語音引擎")
                400, 401, 403 -> ApiKeyValidationResult(
                    false,
                    "API 金鑰無效或無權限（HTTP ${conn.responseCode}）"
                )
                else -> ApiKeyValidationResult(
                    false,
                    "Google 伺服器暫時忙碌（HTTP ${conn.responseCode}），請稍後再試"
                )
            }
        }.getOrElse {
            ApiKeyValidationResult(false, "無法連線至 Google API，請確認網路連線")
        }
    }

    suspend fun resolveWithGemini(
        transcript: String,
        apiKey: String,
        model: String,
        installedApps: List<InstalledAppInfo>
    ): ParsedCommand? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext null
        val modelsToTry = resolveTextNluModels(model)
        for (candidateModel in modelsToTry) {
            val result = runCatching {
                val endpoint =
                    "https://generativelanguage.googleapis.com/v1beta/models/$candidateModel:generateContent?key=$apiKey"
                val appHints = AppAliasCatalog.mergeCatalogWithInstalled(installedApps)
                    .take(35)
                    .joinToString(", ") { "${it.appName}(${it.packageName})" }
                val requestBody = buildRequestJson(transcript, appHints, candidateModel)
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5_000
                    readTimeout = 9_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                conn.outputStream.use { it.write(requestBody.toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode !in 200..299) return@runCatching null
                val rawResponse = conn.inputStream.bufferedReader(
                    Charsets.UTF_8
                ).use { it.readText() }
                parseGeminiHttpResponse(rawResponse, transcript, installedApps)
            }.getOrNull()
            if (result != null) return@withContext result
        }
        null
    }

    suspend fun transcribeAudioWithFallback(
        wavBytes: ByteArray,
        apiKey: String,
        preferredModel: String,
        onModelAttempt: (modelName: String, isFallback: Boolean) -> Unit = { _, _ -> }
    ): AudioTranscriptionResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || wavBytes.size <= 44) {
            return@withContext AudioTranscriptionResult.Failure("尚未設定有效 API 金鑰")
        }

        val audioB64 = Base64.getEncoder().encodeToString(wavBytes)
        val modelsToTry = resolveAudioModelPair(preferredModel)
        var lastError = "無法連線至 Gemini 語音服務"

        for ((index, candidateModel) in modelsToTry.withIndex()) {
            onModelAttempt(candidateModel, index > 0)
            val attempt = callTranscribeSingleModel(audioB64, apiKey.trim(), candidateModel)
            when (attempt) {
                is AudioTranscriptionResult.Success,
                is AudioTranscriptionResult.NoiseIgnored -> return@withContext attempt
                is AudioTranscriptionResult.Failure -> {
                    lastError = attempt.reason
                    if (attempt.reason.contains("401") || attempt.reason.contains("403")) {
                        return@withContext attempt
                    }
                }
            }
        }
        AudioTranscriptionResult.Failure(lastError)
    }

    private fun callTranscribeSingleModel(audioB64: String, apiKey: String, model: String): AudioTranscriptionResult {
        return runCatching {
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val requestBody = buildAudioTranscribeJson(audioB64, model)
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            conn.outputStream.use { it.write(requestBody.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                return AudioTranscriptionResult.Failure("$model 回應 HTTP $code")
            }
            val rawResponse = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val text = parsePlainTextResponse(rawResponse)
            if (text == null) {
                AudioTranscriptionResult.NoiseIgnored(model)
            } else {
                AudioTranscriptionResult.Success(text, model)
            }
        }.getOrElse { ex ->
            AudioTranscriptionResult.Failure("$model 連線逾時或異常（${ex.javaClass.simpleName}）")
        }
    }

    fun parsePlainTextResponse(rawResponseJson: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawResponseJson).jsonObject
            val parts = root["candidates"]
                ?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")
                ?.jsonObject?.get("parts")
                ?.jsonArray
                ?: return null

            val combined = parts
                .mapNotNull { el ->
                    val obj = el.jsonObject
                    val isThought = obj["thought"]?.jsonPrimitive?.booleanOrNull == true
                    if (isThought) null else obj["text"]?.jsonPrimitive?.content
                }
                .joinToString("")
                .trim()
                .trimEnd('。', '.', '！', '!', '？', '?')
                .replace(Regex("""(?<=[\u4e00-\u9fff])\s+(?=[\u4e00-\u9fff\d])"""), "")
                .replace(Regex("""(?<=\d)\s+(?=[\u4e00-\u9fff])"""), "")

            if (combined.isEmpty() || combined.equals("NONE", ignoreCase = true)) {
                null
            } else {
                normalizeSimplifiedCommands(combined)
            }
        }.getOrNull()
    }

    fun normalizeSimplifiedCommands(text: String): String {
        val replacements = listOf(
            "导航" to "導航",
            "打开" to "打開",
            "开启" to "開啟",
            "搜索" to "搜尋",
            "计时" to "計時",
            "闹钟" to "鬧鐘",
            "电话" to "電話",
            "讯息" to "訊息",
            "虾皮" to "蝦皮",
            "音乐" to "音樂",
            "排行" to "排行",
            "点" to "點",
            "分钟" to "分鐘",
            "小时" to "小時",
            "并" to "並"
        )
        var result = text
        for ((simp, trad) in replacements) {
            result = result.replace(simp, trad)
        }
        return result
    }

    fun parseGeminiHttpResponse(
        rawResponseJson: String,
        originalTranscript: String,
        installedApps: List<InstalledAppInfo> = emptyList(),
        nowEpochMs: Long = System.currentTimeMillis()
    ): ParsedCommand? {
        return runCatching {
            val root = json.parseToJsonElement(rawResponseJson).jsonObject
            val parts = root["candidates"]
                ?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")
                ?.jsonObject?.get("parts")
                ?.jsonArray
                ?: return null

            val candidateText = parts
                .mapNotNull { el ->
                    val obj = el.jsonObject
                    val isThought = obj["thought"]?.jsonPrimitive?.booleanOrNull == true
                    if (isThought) null else obj["text"]?.jsonPrimitive?.content
                }
                .joinToString("")
                .trim()
            if (candidateText.isEmpty()) return null

            val cleanJson = candidateText
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val payload = json.decodeFromString<GeminiIntentPayload>(cleanJson)
            val action = runCatching {
                CommandActionType.valueOf(payload.actionType.uppercase())
            }.getOrDefault(CommandActionType.NO_OP)

            val matchedApp = payload.targetAppName?.let {
                AppAliasCatalog.findBestMatch(it, installedApps)
            }
            val resolvedPkg = payload.targetPackage ?: matchedApp?.packageName
            val risk = if (
                action == CommandActionType.CALL_PHONE ||
                (action != CommandActionType.SEND_MESSAGE && payload.riskLevel.uppercase() == "CONFIRM_REQUIRED")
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

    private fun buildAudioTranscribeJson(base64Wav: String, model: String): String {
        val instruction =
            "Transcribe the user's spoken Traditional Chinese (Taiwan) or English voice command verbatim. " +
                "Output ONLY the transcribed text without spaces between Chinese characters. " +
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
                    put("maxOutputTokens", 256)
                    if (model.startsWith("gemini-4")) {
                        put("thinkingConfig", buildJsonObject { put("thinkingLevel", "LOW") })
                    }
                }
            )
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }

    private fun buildRequestJson(transcript: String, appHints: String, model: String): String {
        val actionList = "NAVIGATE|MEDIA_SEARCH|MEDIA_PLAYBACK_SPEED|SET_TIMER|SET_ALARM|OPEN_APP|" +
            "SEND_MESSAGE|CALL_PHONE|WEB_SEARCH|ASK_AI|OPEN_CAMERA|SYSTEM_SETTINGS|NO_OP"
        val systemInstruction = """
            You are Dwyane Bot's Android intent parser. Return ONLY raw JSON matching:
            {
              "actionType": "$actionList",
              "targetAppName": "string or null",
              "targetPackage": "Android package name or null",
              "query": "search query / destination / timer label or null",
              "recipient": "person or phone number or null",
              "messageBody": "message text or null",
              "hour": 0-23 or null,
              "minute": 0-59 or null,
              "durationSeconds": integer seconds or null,
              "spokenReply": "concise Taiwan Traditional Chinese (zh-TW) confirmation using Taiwan terminology (empty string for NO_OP)",
              "riskLevel": "SAFE|CONFIRM_REQUIRED"
            }
            Rule: If speech is NOT a clear executable command (e.g. casual chat or background noise),
            return actionType "NO_OP" with spokenReply "".
            NEVER default to WEB_SEARCH unless the user explicitly asks to search the web.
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
                    if (model.startsWith("gemini-4")) {
                        put("thinkingConfig", buildJsonObject { put("thinkingLevel", "LOW") })
                    }
                }
            )
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }
}
