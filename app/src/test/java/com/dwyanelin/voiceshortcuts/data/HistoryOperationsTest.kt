package com.dwyanelin.voiceshortcuts.data

import android.content.ActivityNotFoundException
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.CommandHistoryEntry
import com.dwyanelin.voiceshortcuts.ui.ExternalBrowserLauncher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryOperationsTest {

    private fun entry(id: String, transcript: String = "指令 $id"): CommandHistoryEntry = CommandHistoryEntry(
        id = id,
        timestampEpochMs = 1_700_000_000_000L,
        rawTranscript = transcript,
        resolvedSummary = "已執行 $transcript",
        actionType = CommandActionType.OPEN_APP,
        sourceEngine = "LOCAL_NLU",
        latencyMs = 4L,
        succeeded = true
    )

    @Test
    fun removeEntryDeletesSingleItemAndReturnsOriginalIndex() {
        val initial = listOf(entry("1"), entry("2"), entry("3"))

        val (remaining, deleted) = HistoryListOperations.removeEntry(initial, "2")

        assertEquals(listOf("1", "3"), remaining.map { it.id })
        assertNotNull(deleted)
        assertEquals("2", deleted!!.entry.id)
        assertEquals(1, deleted.originalIndex)
    }

    @Test
    fun removeEntryReturnsUnchangedListWhenIdNotFound() {
        val initial = listOf(entry("1"), entry("2"))

        val (remaining, deleted) = HistoryListOperations.removeEntry(initial, "missing")

        assertEquals(initial, remaining)
        assertNull(deleted)
    }

    @Test
    fun restoreEntryReinsertsAtOriginalIndexAndIsIdempotent() {
        val initial = listOf(entry("1"), entry("2"), entry("3"))
        val (afterDelete, deleted) = HistoryListOperations.removeEntry(initial, "2")

        val restored = HistoryListOperations.restoreEntry(afterDelete, deleted!!)
        assertEquals(listOf("1", "2", "3"), restored.map { it.id })

        // Duplicate undo invocation must not duplicate the entry
        val restoredAgain = HistoryListOperations.restoreEntry(restored, deleted)
        assertEquals(listOf("1", "2", "3"), restoredAgain.map { it.id })
    }

    @Test
    fun restoreEntryClampsOutOfBoundsIndexAndHonorsMaxEntries() {
        val deletedTail = DeletedHistoryItem(entry = entry("tail"), originalIndex = 10)
        val restored = HistoryListOperations.restoreEntry(
            history = listOf(entry("a"), entry("b")),
            deleted = deletedTail,
            maxEntries = 3
        )
        assertEquals(listOf("a", "b", "tail"), restored.map { it.id })

        val capped = HistoryListOperations.restoreEntry(
            history = listOf(entry("a"), entry("b"), entry("c")),
            deleted = DeletedHistoryItem(entry = entry("head"), originalIndex = 0),
            maxEntries = 3
        )
        assertEquals(listOf("head", "a", "b"), capped.map { it.id })
    }

    @Test
    fun externalBrowserLauncherPrefersChromeAndFallsBackToSystemBrowser() {
        assertEquals("com.android.chrome", ExternalBrowserLauncher.CHROME_PACKAGE)
        assertEquals("https://aistudio.google.com/apikey", ExternalBrowserLauncher.GEMINI_API_KEY_URL)
        assertEquals("https://www.notion.so/profile/integrations", ExternalBrowserLauncher.NOTION_INTEGRATIONS_URL)

        var fallbackCalled = false
        val chromeResult = ExternalBrowserLauncher.launchWithFallback(
            launchChrome = {},
            launchFallback = { fallbackCalled = true }
        )
        assertEquals(ExternalBrowserLauncher.LaunchOutcome.OPENED_CHROME, chromeResult)
        assertFalse(fallbackCalled)

        var fallbackInvoked = false
        val fallbackResult = ExternalBrowserLauncher.launchWithFallback(
            launchChrome = { throw ActivityNotFoundException("Chrome unavailable") },
            launchFallback = { fallbackInvoked = true }
        )
        assertEquals(ExternalBrowserLauncher.LaunchOutcome.OPENED_FALLBACK_BROWSER, fallbackResult)
        assertTrue(fallbackInvoked)
    }

    @Test
    fun externalBrowserLauncherReportsNoBrowserFoundWhenAllFail() {
        val noneResult = ExternalBrowserLauncher.launchWithFallback(
            launchChrome = { throw ActivityNotFoundException("No Chrome") },
            launchFallback = { throw ActivityNotFoundException("No Browser") }
        )
        assertEquals(ExternalBrowserLauncher.LaunchOutcome.NO_BROWSER_FOUND, noneResult)
    }
}
