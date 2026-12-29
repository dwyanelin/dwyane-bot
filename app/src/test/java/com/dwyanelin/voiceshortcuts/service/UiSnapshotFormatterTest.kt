package com.dwyanelin.voiceshortcuts.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiSnapshotFormatterTest {

    @Test
    fun `captures topmost modal bottom sheet window ahead of underlying activity and strips empty wrappers`() {
        val pkg = "app.rvx.android.apps.youtube.music"
        val bottomSheet = UiSnapshotWindow(
            packageName = pkg,
            layer = 3,
            active = true,
            nodes = listOf(
                UiSnapshotNode(viewId = "design_bottom_sheet", className = "android.widget.FrameLayout"),
                UiSnapshotNode(viewId = "menu_list", className = "androidx.recyclerview.widget.RecyclerView", scrollable = true),
                UiSnapshotNode(viewId = "menu_item", text = "播放速度", clickable = true),
                UiSnapshotNode(viewId = "speed_slider", className = "android.widget.SeekBar")
            )
        )
        val activityWindow = UiSnapshotWindow(
            packageName = pkg,
            layer = 1,
            active = false,
            nodes = listOf(
                UiSnapshotNode(viewId = "action_bar_root"),
                UiSnapshotNode(viewId = "content"),
                UiSnapshotNode(viewId = "mini_player_title", text = "On My Way")
            )
        )

        val report = UiSnapshotFormatter.format(pkg, listOf(bottomSheet, activityWindow))
        assertEquals(2, report.windowCount)
        assertEquals(4, report.nodeCount)
        assertTrue(report.text.startsWith("=== 語音捷徑 UI Snapshot ($pkg | 4 nodes / 2 win) ==="))
        assertTrue(report.text.contains("--- Window #1 (active=true, layer=3"))
        assertTrue(report.text.contains("[L] id=menu_list"))
        assertTrue(report.text.contains("[C] id=menu_item | txt=播放速度"))
        assertTrue(report.text.contains("id=speed_slider | txt= | desc= | cls=SeekBar"))
        assertFalse(report.text.contains("id=action_bar_root"))
        assertFalse(report.text.contains("id=design_bottom_sheet"))
        assertTrue(report.text.indexOf("播放速度") < report.text.indexOf("On My Way"))
    }

    @Test
    fun `falls back to hidden visibility nodes when modal overlay reports visibleToUser false`() {
        val pkg = "app.rvx.android.apps.youtube.music"
        val modalWindow = UiSnapshotWindow(
            packageName = pkg,
            layer = 2,
            active = true,
            nodes = listOf(
                UiSnapshotNode(
                    viewId = "bottom_sheet_row",
                    text = "睡眠計時器",
                    clickable = true,
                    visibleToUser = false
                )
            )
        )

        val report = UiSnapshotFormatter.format(pkg, listOf(modalWindow))
        assertEquals(1, report.nodeCount)
        assertTrue(report.text.contains("[CH] id=bottom_sheet_row | txt=睡眠計時器"))
    }

    @Test
    fun `redacts long text and strips control characters beyond 24 characters`() {
        val longText = "Sabrina\u0000\r\nCarpenter, Alan Walker & Farruko"
        val window = UiSnapshotWindow(
            packageName = "com.example.app",
            nodes = listOf(
                UiSnapshotNode(
                    viewId = "subtitle",
                    text = longText,
                    contentDescription = "這是一段超過二十四個字的私人訊息預覽內容用來測試遮罩保護"
                )
            )
        )

        val report = UiSnapshotFormatter.format("com.example.app", listOf(window))
        assertTrue(report.text.contains("Sabrina Carp…(len="))
        assertFalse(report.text.contains("\u0000"))
        assertFalse(report.text.contains("\r"))
        assertFalse(report.text.contains("Farruko"))
        assertFalse(report.text.contains("遮罩保護"))
    }

    @Test
    fun `reports clear diagnostic line when no windows or nodes are available`() {
        val emptyReport = UiSnapshotFormatter.format("unknown", emptyList())
        assertEquals(0, emptyReport.nodeCount)
        assertTrue(emptyReport.text.contains("windows=0"))

        val noNodeReport = UiSnapshotFormatter.format(
            "com.example.app",
            listOf(UiSnapshotWindow(packageName = "com.example.app", nodes = emptyList()))
        )
        assertEquals(0, noNodeReport.nodeCount)
        assertTrue(noNodeReport.text.contains("未擷取到可讀取元件"))
    }
}
