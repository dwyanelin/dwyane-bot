package com.dwyanelin.dwyanebot.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotionClientTest {

    @Test
    fun `extracts canonical Notion UUID from share URLs and raw hex IDs`() {
        val pageUrl = "https://www.notion.so/dwyane/My-Todo-1a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d?pvs=4"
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
}
