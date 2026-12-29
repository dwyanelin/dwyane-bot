package com.dwyanelin.voiceshortcuts.data

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class NotionWriteResult(
    val succeeded: Boolean,
    val message: String
)

object NotionClient {

    private const val NOTION_API_BASE_URL = "https://api.notion.com"
    private const val NOTION_VERSION = "2022-06-28"
    internal const val NOTION_VERSION_BLOCK_POSITION = "2026-03-11"
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Extracts a canonical 36-char Notion UUID (8-4-4-4-12) from a full Notion share URL
     * (page or database, with or without query params like ?v=...) or a raw 32-char hex ID.
     */
    fun extractNotionId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val withoutQuery = trimmed.substringBefore("?").substringBefore("#")

        val dashedUuid = Regex(
            """([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})"""
        ).findAll(withoutQuery).lastOrNull()?.groupValues?.get(1)
        if (dashedUuid != null) return dashedUuid.lowercase()

        val compactHex = Regex("""([0-9a-fA-F]{32})""")
            .findAll(withoutQuery)
            .lastOrNull()
            ?.groupValues
            ?.get(1)
            ?.lowercase()
            ?: return null

        return "${compactHex.substring(0, 8)}-${compactHex.substring(8, 12)}-" +
            "${compactHex.substring(12, 16)}-${compactHex.substring(16, 20)}-" +
            compactHex.substring(20, 32)
    }

    suspend fun validateToken(rawToken: String): ApiKeyValidationResult = withContext(
        Dispatchers.IO
    ) {
        val token = rawToken.trim()
        if (token.length < 16) {
            return@withContext ApiKeyValidationResult(false, "Notion Token 格式不完整，請確認已完整複製")
        }
        runCatching {
            val conn = openNotionConnection("https://api.notion.com/v1/users/me", "GET", token)
            when (conn.responseCode) {
                in 200..299 -> ApiKeyValidationResult(true, "Notion Integration Token 驗證成功，已啟用背景直寫")
                401, 403 -> ApiKeyValidationResult(
                    false,
                    "Notion Token 無效或無權限（HTTP ${conn.responseCode}）"
                )
                else -> ApiKeyValidationResult(false, "Notion 伺服器暫時忙碌（HTTP ${conn.responseCode}）")
            }
        }.getOrElse {
            ApiKeyValidationResult(false, "無法連線至 Notion API，請確認網路連線")
        }
    }

    suspend fun appendItem(
        token: String,
        targetUrlOrId: String,
        content: String,
        isTodo: Boolean,
        baseUrl: String = NOTION_API_BASE_URL
    ): NotionWriteResult = withContext(Dispatchers.IO) {
        val trimmedToken = token.trim()
        if (trimmedToken.isEmpty()) {
            return@withContext NotionWriteResult(false, "尚未設定 Notion Token，請先到設定頁完成驗證")
        }
        val targetId = extractNotionId(targetUrlOrId)
            ?: return@withContext NotionWriteResult(false, "尚未設定有效的 Notion 頁面或資料庫網址")

        val titleProperty = detectDatabaseTitleProperty(trimmedToken, targetId, baseUrl)
        if (titleProperty != null) {
            createDatabaseRow(trimmedToken, targetId, titleProperty, content, isTodo, baseUrl)
        } else {
            prependBlockToPage(trimmedToken, targetId, content, isTodo, baseUrl)
        }
    }

    private fun detectDatabaseTitleProperty(token: String, targetId: String, baseUrl: String): String? {
        return runCatching {
            val conn = openNotionConnection(
                "$baseUrl/v1/databases/$targetId",
                "GET",
                token
            )
            if (conn.responseCode !in 200..299) return@runCatching null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val props = json.parseToJsonElement(body).jsonObject["properties"]?.jsonObject
                ?: return@runCatching "Name"
            props.entries.firstOrNull { (_, propValue) ->
                propValue.jsonObject["type"]?.jsonPrimitive?.content == "title"
            }?.key ?: "Name"
        }.getOrNull()
    }

    private fun createDatabaseRow(
        token: String,
        databaseId: String,
        titlePropertyName: String,
        content: String,
        isTodo: Boolean,
        baseUrl: String
    ): NotionWriteResult {
        return runCatching {
            val payload = buildJsonObject {
                put("parent", buildJsonObject { put("database_id", databaseId) })
                put(
                    "properties",
                    buildJsonObject {
                        put(
                            titlePropertyName,
                            buildJsonObject {
                                put(
                                    "title",
                                    JsonArray(
                                        listOf(
                                            buildJsonObject {
                                                put(
                                                    "text",
                                                    buildJsonObject { put("content", content) }
                                                )
                                            }
                                        )
                                    )
                                )
                            }
                        )
                    }
                )
            }
            val conn = openNotionConnection("$baseUrl/v1/pages", "POST", token)
            conn.doOutput = true
            val encoded = json.encodeToString(JsonObject.serializer(), payload)
            conn.outputStream.use { it.write(encoded.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code in 200..299) {
                val label = if (isTodo) "Notion 待辦資料庫" else "Notion 靈感資料庫"
                NotionWriteResult(true, "已新增至$label：$content")
            } else {
                NotionWriteResult(
                    false,
                    "Notion 寫入失敗（HTTP $code），請確認已在該頁右上角 Connections 授權你的 Integration"
                )
            }
        }.getOrElse {
            NotionWriteResult(false, "連線 Notion 異常，請確認網路狀態")
        }
    }

    /**
     * Builds the Notion API `2026-03-11` `PATCH /v1/blocks/{id}/children` payload
     * with `position.type = "start"` so new to-do / idea items appear at the top of the page.
     */
    internal fun buildPrependBlockPayload(content: String, isTodo: Boolean): JsonObject {
        val richText = JsonArray(
            listOf(
                buildJsonObject {
                    put("type", "text")
                    put("text", buildJsonObject { put("content", content) })
                }
            )
        )
        val block = if (isTodo) {
            buildJsonObject {
                put("object", "block")
                put("type", "to_do")
                put(
                    "to_do",
                    buildJsonObject {
                        put("rich_text", richText)
                        put("checked", JsonPrimitive(false))
                    }
                )
            }
        } else {
            buildJsonObject {
                put("object", "block")
                put("type", "bulleted_list_item")
                put("bulleted_list_item", buildJsonObject { put("rich_text", richText) })
            }
        }
        return buildJsonObject {
            put("position", buildJsonObject { put("type", "start") })
            put("children", JsonArray(listOf(block)))
        }
    }

    private fun prependBlockToPage(token: String, pageId: String, content: String, isTodo: Boolean, baseUrl: String): NotionWriteResult {
        return runCatching {
            val payload = buildPrependBlockPayload(content = content, isTodo = isTodo)
            val conn = openNotionConnection(
                endpoint = "$baseUrl/v1/blocks/$pageId/children",
                method = "PATCH",
                token = token,
                notionVersion = NOTION_VERSION_BLOCK_POSITION
            )
            conn.doOutput = true
            val encoded = json.encodeToString(JsonObject.serializer(), payload)
            conn.outputStream.use { it.write(encoded.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code in 200..299) {
                val label = if (isTodo) "Notion 待辦清單" else "Notion 靈感筆記"
                NotionWriteResult(true, "已置頂記錄至$label：$content")
            } else {
                NotionWriteResult(
                    false,
                    "Notion 寫入失敗（HTTP $code），請確認已在該頁右上角 Connections 授權你的 Integration"
                )
            }
        }.getOrElse {
            NotionWriteResult(false, "連線 Notion 異常，請確認網路狀態")
        }
    }

    private fun openNotionConnection(
        endpoint: String,
        method: String,
        token: String,
        notionVersion: String = NOTION_VERSION
    ): HttpURLConnection {
        return (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 6_000
            readTimeout = 9_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Notion-Version", notionVersion)
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
    }
}
