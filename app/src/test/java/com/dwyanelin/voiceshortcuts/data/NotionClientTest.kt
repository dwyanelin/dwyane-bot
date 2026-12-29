package com.dwyanelin.voiceshortcuts.data

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotionClientTest {

    @Test
    fun `extracts canonical Notion UUID from share URLs and raw hex IDs`() {
        val pageUrl = "https://www.notion.so/workspace/My-Todo-1a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d?pvs=4"
        assertEquals(
            "1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
            NotionClient.extractNotionId(pageUrl)
        )

        val dbUrl = "https://www.notion.so/abcdef0123456789abcdef0123456789?v=99999999999999999999999999999999"
        assertEquals(
            "abcdef01-2345-6789-abcd-ef0123456789",
            NotionClient.extractNotionId(dbUrl)
        )

        assertNull(NotionClient.extractNotionId("https://www.notion.so/invalid"))
    }

    @Test
    fun `buildPrependBlockPayload inserts unchecked to_do block at start position`() {
        assertEquals("2026-03-11", NotionClient.NOTION_VERSION_BLOCK_POSITION)

        val payload = NotionClient.buildPrependBlockPayload(
            content = "去藥局買維他命",
            isTodo = true
        )
        assertEquals("start", payload["position"]?.jsonObject?.get("type")?.jsonPrimitive?.content)

        val children = payload["children"]!!.jsonArray
        assertEquals(1, children.size)
        val block = children[0].jsonObject
        assertEquals("block", block["object"]?.jsonPrimitive?.content)
        assertEquals("to_do", block["type"]?.jsonPrimitive?.content)

        val todoObj = block["to_do"]!!.jsonObject
        assertFalse(todoObj["checked"]!!.jsonPrimitive.boolean)
        val textContent = todoObj["rich_text"]!!.jsonArray[0].jsonObject["text"]!!
            .jsonObject["content"]!!.jsonPrimitive.content
        assertEquals("去藥局買維他命", textContent)
    }

    @Test
    fun `buildPrependBlockPayload inserts bulleted_list_item block at start position for ideas`() {
        val payload = NotionClient.buildPrependBlockPayload(
            content = "週末寫新點子草稿",
            isTodo = false
        )
        assertEquals("start", payload["position"]?.jsonObject?.get("type")?.jsonPrimitive?.content)

        val block = payload["children"]!!.jsonArray[0].jsonObject
        assertEquals("bulleted_list_item", block["type"]?.jsonPrimitive?.content)
        val textContent = block["bulleted_list_item"]!!.jsonObject["rich_text"]!!
            .jsonArray[0].jsonObject["text"]!!.jsonObject["content"]!!.jsonPrimitive.content
        assertEquals("週末寫新點子草稿", textContent)
    }

    @Test
    fun `appendItem creates database row when target resolves as database`() = runBlocking {
        var receivedVersion: String? = null
        var receivedPageBody: String? = null
        val server = ServerSocket(0)
        val worker = thread {
            repeat(2) {
                server.accept().use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    val requestLine = reader.readLine().orEmpty()
                    var contentLength = 0
                    var line = reader.readLine()
                    while (!line.isNullOrEmpty()) {
                        if (line.startsWith("Notion-Version:", ignoreCase = true) && requestLine.startsWith("POST")) {
                            receivedVersion = line.substringAfter(":").trim()
                        }
                        if (line.startsWith("Content-Length:", ignoreCase = true)) {
                            contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                        }
                        line = reader.readLine()
                    }
                    if (contentLength > 0) {
                        val buf = CharArray(contentLength)
                        reader.read(buf, 0, contentLength)
                        receivedPageBody = String(buf)
                    }
                    val respBody = if (requestLine.startsWith("GET")) {
                        """{"properties":{"任務":{"type":"title"}}}"""
                    } else {
                        """{"id":"page-1"}"""
                    }
                    val bytes = respBody.toByteArray(Charsets.UTF_8)
                    val httpResp = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: application/json\r\n" +
                        "Content-Length: ${bytes.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    socket.getOutputStream().apply {
                        write(httpResp.toByteArray(Charsets.UTF_8))
                        write(bytes)
                        flush()
                    }
                }
            }
        }
        try {
            val result = NotionClient.appendItem(
                token = "ntn_dummy_test_token_123456",
                targetUrlOrId = "1a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d",
                content = "買咖啡豆",
                isTodo = true,
                baseUrl = "http://127.0.0.1:${server.localPort}"
            )
            worker.join(3_000)
            assertTrue(result.succeeded)
            assertEquals("2022-06-28", receivedVersion)
            assertTrue(receivedPageBody.orEmpty().contains("任務"))
            assertTrue(receivedPageBody.orEmpty().contains("買咖啡豆"))
        } finally {
            server.close()
        }
    }
}
