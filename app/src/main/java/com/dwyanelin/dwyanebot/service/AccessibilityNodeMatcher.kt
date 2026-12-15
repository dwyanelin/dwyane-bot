package com.dwyanelin.dwyanebot.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.dwyanelin.dwyanebot.domain.automation.UiStepRule

/**
 * Node matching, ancestor-aware clicking, IME submission, and privacy-redacted UI snapshot
 * helpers for DwyaneAccessibilityService.
 */
object AccessibilityNodeMatcher {

    fun findMatchingNode(root: AccessibilityNodeInfo?, rule: UiStepRule): AccessibilityNodeInfo? {
        if (root == null) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        var fallbackCandidate: AccessibilityNodeInfo? = null

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            if (rule.excludeViewIdHints.any { it.isNotBlank() && viewId.contains(it.lowercase()) }) {
                continue
            }
            val matchScore = scoreNode(node, rule)
            if (matchScore >= 2) {
                return node
            }
            if (matchScore == 1 && fallbackCandidate == null) {
                fallbackCandidate = node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return fallbackCandidate
    }

    fun findEditableNode(root: AccessibilityNodeInfo?, rule: UiStepRule): AccessibilityNodeInfo? {
        if (root == null) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        var firstEditable: AccessibilityNodeInfo? = null

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isEditable && node.isVisibleToUser) {
                if (firstEditable == null) firstEditable = node
                if (scoreNode(node, rule) > 0) return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return firstEditable
    }

    /**
     * Returns a visible editable node ONLY when it strictly matches the rule's viewId/text/desc hints.
     * Used for state-aware skipping (e.g., jumping straight to search input if search bar is already open,
     * without falsely matching an unrelated chat composer EditText).
     */
    fun findStrictEditableNode(root: AccessibilityNodeInfo?, rule: UiStepRule): AccessibilityNodeInfo? {
        if (root == null) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isEditable && node.isVisibleToUser && scoreNode(node, rule) > 0) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
    }

    fun findResultNodeByText(root: AccessibilityNodeInfo?, targetText: String): AccessibilityNodeInfo? {
        if (root == null || targetText.isBlank()) return null
        val needle = targetText.trim().lowercase()
        val tokens = needle.split(Regex("\\s+")).filter { it.length >= 2 }
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        var partialMatch: AccessibilityNodeInfo? = null
        var tokenMatch: AccessibilityNodeInfo? = null

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            if (viewId.contains("mini_player") || viewId.contains("miniplayer") || viewId.contains("floaty_bar")) {
                continue
            }
            val isSearchHeader = viewId.contains("search")
            if (!node.isEditable && !isSearchHeader && node.isVisibleToUser) {
                val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
                val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
                if (text == needle || desc == needle) return node
                if (partialMatch == null && (text.contains(needle) || desc.contains(needle))) {
                    partialMatch = node
                } else if (tokenMatch == null && matchesAnyToken(text, desc, tokens)) {
                    tokenMatch = node
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return partialMatch ?: tokenMatch
    }

    private fun matchesAnyToken(text: String, desc: String, tokens: List<String>): Boolean =
        tokens.any { tok -> text.contains(tok) || desc.contains(tok) }

    fun injectText(node: AccessibilityNodeInfo, payload: String): Boolean {
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, payload)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun submitImeOrClick(service: AccessibilityService, root: AccessibilityNodeInfo?, rule: UiStepRule): Boolean {
        val editable = findEditableNode(root, rule)
        if (editable != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val imeOk = editable.performAction(
                AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id
            )
            if (imeOk) return true
        }
        val submitBtn = findMatchingNode(root, rule)
        if (submitBtn != null && !submitBtn.isEditable) {
            return clickNodeOrAncestor(service, submitBtn)
        }
        return false
    }

    fun clickNodeOrAncestor(service: AccessibilityService, node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 6) {
            if (current.isClickable) {
                if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            }
            current = current.parent
            depth++
        }
        return tapNodeBounds(service, node)
    }

    private fun tapNodeBounds(service: AccessibilityService, node: AccessibilityNodeInfo): Boolean {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() <= 0 || rect.height() <= 0) return false
        val path = Path().apply {
            moveTo(rect.exactCenterX(), rect.exactCenterY())
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return service.dispatchGesture(gesture, null, null)
    }

    private fun scoreNode(node: AccessibilityNodeInfo, rule: UiStepRule): Int {
        if (!node.isVisibleToUser) return 0
        val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
        val viewId = node.viewIdResourceName?.lowercase().orEmpty()

        val idMatch = rule.viewIdHints.any { hint ->
            hint.isNotBlank() && viewId.contains(hint.lowercase())
        }
        val exactTextOrDesc = rule.textHints.any { text == it.lowercase() } ||
            rule.descHints.any { desc == it.lowercase() }
        val partialTextOrDesc = rule.textHints.any { text.contains(it.lowercase()) } ||
            rule.descHints.any { desc.contains(it.lowercase()) }

        return when {
            idMatch || exactTextOrDesc -> 2
            partialTextOrDesc -> 1
            else -> 0
        }
    }

    fun captureRedactedUiSnapshot(root: AccessibilityNodeInfo?, pkgName: String): String {
        if (root == null) return "無法讀取目前畫面元件（pkg=$pkgName）"
        val lines = mutableListOf("=== Dwyane UI Snapshot ($pkgName) ===")
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty() && lines.size < 70) {
            val node = queue.removeFirst()
            formatSnapshotNode(node)?.let { lines.add(it) }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return lines.joinToString("\n")
    }

    private fun formatSnapshotNode(node: AccessibilityNodeInfo): String? {
        if (!node.isVisibleToUser) return null
        val id = node.viewIdResourceName?.substringAfter("/") ?: ""
        val safeText = redactIfPrivate(node.text?.toString()?.trim().orEmpty())
        val safeDesc = redactIfPrivate(node.contentDescription?.toString()?.trim().orEmpty())
        val hasInfo = id.isNotEmpty() || safeText.isNotEmpty() || safeDesc.isNotEmpty() || node.isEditable
        if (!hasInfo) return null
        val flags = buildString {
            if (node.isClickable) append("C")
            if (node.isEditable) append("E")
        }
        return "[$flags] id=$id | txt=$safeText | desc=$safeDesc"
    }

    private fun redactIfPrivate(raw: String): String {
        if (raw.length <= 24) return raw.replace("\n", " ")
        return "${raw.take(12)}…(len=${raw.length})"
    }
}
