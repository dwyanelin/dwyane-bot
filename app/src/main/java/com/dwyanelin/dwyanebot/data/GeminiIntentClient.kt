package com.dwyanelin.dwyanebot.data

import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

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
            "并" to "並",
            "说" to "說",
            "传" to "傳",
            "发" to "發",
            "讲" to "講",
            "给" to "給"
        )
        var result = text
        for ((simp, trad) in replacements) {
            result = result.replace(simp, trad)
        }
        return result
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
}
