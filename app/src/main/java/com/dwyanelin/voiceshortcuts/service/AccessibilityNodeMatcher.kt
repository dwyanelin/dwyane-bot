package com.dwyanelin.voiceshortcuts.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.dwyanelin.voiceshortcuts.BuildConfig
import com.dwyanelin.voiceshortcuts.domain.automation.UiStepRule

/**
 * Node matching, ancestor-aware clicking, IME submission, and privacy-redacted UI snapshot
 * helpers for UiAutomationAccessibilityService.
 */
object AccessibilityNodeMatcher {
    private const val TAG = "UiAutomationA11y"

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

    /**
     * Same as [findMatchingNode], but restricted to visible nodes positioned within the top
     * header band (`rect.top < maxTopPx`) so list-item overflow buttons in the body are never matched.
     */
    fun findHeaderMatchingNode(root: AccessibilityNodeInfo?, rule: UiStepRule, maxTopPx: Int): AccessibilityNodeInfo? {
        if (root == null || maxTopPx <= 0) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        val rect = Rect()
        var bestNode: AccessibilityNodeInfo? = null
        var bestScore = 0
        var bestTop = Int.MAX_VALUE

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            if (rule.excludeViewIdHints.any { it.isNotBlank() && viewId.contains(it.lowercase()) }) {
                continue
            }
            val matchScore = scoreNode(node, rule)
            if (matchScore > 0) {
                node.getBoundsInScreen(rect)
                val inHeaderBand = rect.width() > 0 && rect.height() > 0 && rect.top in 0 until maxTopPx
                val isBetter = matchScore > bestScore || (matchScore == bestScore && rect.top < bestTop)
                if (inHeaderBand && isBetter) {
                    bestNode = node
                    bestScore = matchScore
                    bestTop = rect.top
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return bestNode
    }

    /**
     * Detects whether a minimized player bar or bottom navigation bar (`pivot_bar`) is currently
     * visible on screen (indicating the user is on Home / Explore / Search rather than full player).
     */
    fun hasVisibleMiniPlayerOrBottomNav(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val markers = listOf(
            "mini_player_metadata",
            "mini_player_title",
            "floaty_bar_subtitle_text",
            "floaty_bar_title_text",
            "pivot_bar"
        )
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        val rect = Rect()
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (isVisibleMarkerNode(node, markers, rect)) return true
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return false
    }

    private fun isVisibleMarkerNode(node: AccessibilityNodeInfo, markers: List<String>, rect: Rect): Boolean {
        if (!node.isVisibleToUser) return false
        val viewId = node.viewIdResourceName?.lowercase().orEmpty()
        if (markers.none { viewId.contains(it) }) return false
        node.getBoundsInScreen(rect)
        return rect.width() > 0 && rect.height() > 0
    }

    /**
     * Locates the top-right overflow (`⋮`) icon button on an expanded media player page
     * when viewId/contentDescription labels vary across RVX / YouTube Music builds.
     */
    fun findPlayerTopRightButton(root: AccessibilityNodeInfo?, screenWidth: Int, screenHeight: Int): AccessibilityNodeInfo? {
        if (root == null || screenWidth <= 0 || screenHeight <= 0) return null
        val minLeft = (screenWidth * 0.78f).toInt()
        val minTop = (screenHeight * 0.03f).toInt()
        val maxTop = (screenHeight * 0.16f).toInt()
        val maxBtnWidth = (screenWidth * 0.22f).toInt()
        val maxBtnHeight = (screenHeight * 0.10f).toInt()
        val excluded = listOf("avatar", "account", "search", "mini_player", "pivot_bar", "toolbar")

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        val rect = Rect()
        var best: AccessibilityNodeInfo? = null
        var bestRight = -1

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            if (excluded.any { viewId.contains(it) }) continue
            if (node.isVisibleToUser && node.isClickable) {
                node.getBoundsInScreen(rect)
                val inHeader = rect.left >= minLeft && rect.top in minTop..maxTop
                val iconSized = rect.width() in 36..maxBtnWidth && rect.height() in 36..maxBtnHeight
                if (inHeader && iconSized && rect.right > bestRight) {
                    best = node
                    bestRight = rect.right
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return best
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

    /**
     * Locates a clickable button in the top-right corner of an app's header bar
     * (e.g. Shopee's DRE search sort icon whose custom canvas omits text/desc/viewId).
     */
    fun findTopRightHeaderButton(
        root: AccessibilityNodeInfo?,
        containerIdHints: List<String>,
        screenWidth: Int,
        screenHeight: Int
    ): AccessibilityNodeInfo? {
        if (root == null || screenWidth <= 0 || screenHeight <= 0) return null
        val container = if (containerIdHints.isNotEmpty()) {
            findContainerById(root, containerIdHints)
        } else {
            null
        }
        if (containerIdHints.isNotEmpty() && container == null) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "findTopRightHeaderButton container not found hints=$containerIdHints")
            }
            return null
        }
        val scopeRoot = container ?: root

        val minLeft = (screenWidth * 0.84f).toInt()
        val minTop = (screenHeight * 0.03f).toInt()
        val maxTop = (screenHeight * 0.10f).toInt()
        val maxBtnWidth = (screenWidth * 0.18f).toInt()
        val maxBtnHeight = (screenHeight * 0.08f).toInt()

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(scopeRoot)
        var best: AccessibilityNodeInfo? = null
        var bestTop = Int.MAX_VALUE
        var bodyClickableCount = 0
        val rect = Rect()

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser && node.isClickable) {
                node.getBoundsInScreen(rect)
                if (rect.top >= maxTop) {
                    bodyClickableCount++
                }
                val inHeader = rect.left >= minLeft && rect.top in minTop..maxTop
                val iconSized = rect.width() in 36..maxBtnWidth && rect.height() in 36..maxBtnHeight
                if (inHeader && iconSized && rect.top < bestTop) {
                    best = node
                    bestTop = rect.top
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        val readyBest = if (containerIdHints.isNotEmpty() && bodyClickableCount < 2) {
            null
        } else {
            best
        }
        if (BuildConfig.DEBUG) {
            val bestBounds = readyBest?.let { b -> Rect().also { b.getBoundsInScreen(it) }.toString() }
            Log.d(
                TAG,
                "findTopRightHeaderButton best=$bestBounds bodyClk=$bodyClickableCount " +
                    "screen=${screenWidth}x$screenHeight"
            )
        }
        return readyBest
    }

    /**
     * Locates a stacked vertical dropdown menu container with [expectedRows] full-width clickable rows
     * (e.g. Shopee's 5-item DRE sort dropdown) and returns the child at [rowIndex].
     */
    fun findOverlayDropdownRow(
        root: AccessibilityNodeInfo?,
        rowIndex: Int,
        screenWidth: Int,
        screenHeight: Int,
        expectedRows: Int = 5
    ): AccessibilityNodeInfo? {
        if (root == null || rowIndex !in 0 until expectedRows) return null
        if (screenWidth <= 0 || screenHeight <= 0) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser && node.childCount == expectedRows &&
                isStackedClickableDropdown(node, screenWidth, screenHeight)
            ) {
                val chosen = node.getChild(rowIndex)
                logNodeMatch("findOverlayDropdownRow row=$rowIndex", chosen)
                return chosen
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "findOverlayDropdownRow not found expectedRows=$expectedRows")
        }
        return null
    }

    private fun logNodeMatch(label: String, node: AccessibilityNodeInfo?) {
        if (!BuildConfig.DEBUG) return
        val rect = node?.let { n -> Rect().also { n.getBoundsInScreen(it) }.toString() }
        Log.d(TAG, "$label bounds=$rect")
    }

    private fun findContainerById(root: AccessibilityNodeInfo, hints: List<String>): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            if (node.isVisibleToUser && hints.any { id.contains(it.lowercase()) }) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
    }

    private fun isStackedClickableDropdown(container: AccessibilityNodeInfo, screenWidth: Int, screenHeight: Int): Boolean {
        val minRowWidth = (screenWidth * 0.85f).toInt()
        val maxRowHeight = (screenHeight * 0.12f).toInt()
        val rect = Rect()
        var prevBottom = -1
        for (i in 0 until container.childCount) {
            val child = container.getChild(i) ?: return false
            if (!child.isVisibleToUser || !child.isClickable) return false
            child.getBoundsInScreen(rect)
            val validSize = rect.width() >= minRowWidth && rect.height() in 60..maxRowHeight
            val stacked = prevBottom < 0 || rect.top >= prevBottom - 10
            if (!validSize || !stacked) return false
            prevBottom = rect.bottom
        }
        return true
    }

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

    fun tapNodeBounds(service: AccessibilityService, node: AccessibilityNodeInfo): Boolean {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() <= 0 || rect.height() <= 0) return false
        val path = Path().apply {
            moveTo(rect.exactCenterX(), rect.exactCenterY())
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = service.dispatchGesture(gesture, null, null)
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "tapNodeBounds (${rect.exactCenterX()},${rect.exactCenterY()}) dispatched=$dispatched")
        }
        return dispatched
    }

    /**
     * Checks whether a player overflow modal / bottom sheet has actually finished rendering on screen
     * so menu scrolling doesn't fire prematurely on the background player before the sheet appears.
     */
    fun isOverflowMenuReadyForScroll(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val idMarkers = listOf("touch_outside", "design_bottom_sheet", "bottom_sheet", "sheet_container")
        val textMarkers = listOf(
            "開始播放合輯",
            "加入待播清單",
            "儲存到媒體庫",
            "關閉待播清單",
            "睡眠計時器",
            "畫質",
            "字幕",
            "start radio",
            "add to queue",
            "sleep timer",
            "quality",
            "captions"
        )
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (isOverflowMenuNode(node, idMarkers, textMarkers)) return true
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return false
    }

    private fun isOverflowMenuNode(node: AccessibilityNodeInfo, idMarkers: List<String>, textMarkers: List<String>): Boolean {
        if (!node.isVisibleToUser) return false
        val viewId = node.viewIdResourceName?.lowercase().orEmpty()
        if (idMarkers.any { viewId.contains(it) }) return true
        val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
        return text.isNotEmpty() && textMarkers.any { text.contains(it) }
    }

    /**
     * Scrolls a visible popup menu / bottom sheet / dialog list forward to reveal off-screen items
     * such as "播放速度" below the fold in RVX Music's 3-dot overflow menu.
     */
    fun scrollMenuForward(service: AccessibilityService, root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val scrollable = findBestVerticalScrollable(root)
        if (scrollable != null && scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "scrollMenuForward via ACTION_SCROLL_FORWARD id=${scrollable.viewIdResourceName}")
            }
            return true
        }
        return swipeUpInsideRoot(service, root)
    }

    private fun findBestVerticalScrollable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        val rect = Rect()
        var best: AccessibilityNodeInfo? = null
        var bestHeight = 0

        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val isIgnored = viewId.contains("mini_player") ||
                viewId.contains("pivot_bar") ||
                viewId.contains("view_pager") ||
                viewId.contains("chip_cloud")
            if (!isIgnored && node.isVisibleToUser && node.isScrollable) {
                val canScrollForward = node.actionList.any {
                    it.id == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                }
                node.getBoundsInScreen(rect)
                val looksVertical = rect.height() > 160 && rect.height() >= (rect.width() * 0.4f).toInt()
                if (canScrollForward && looksVertical && rect.height() > bestHeight) {
                    best = node
                    bestHeight = rect.height()
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return best
    }

    private fun swipeUpInsideRoot(service: AccessibilityService, root: AccessibilityNodeInfo): Boolean {
        val rect = Rect()
        root.getBoundsInScreen(rect)
        if (rect.width() < 120 || rect.height() < 240) return false
        val centerX = rect.exactCenterX()
        val startY = rect.top + rect.height() * 0.78f
        val endY = rect.top + rect.height() * 0.30f
        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 240L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = service.dispatchGesture(gesture, null, null)
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "swipeUpInsideRoot ($centerX, $startY->$endY) dispatched=$dispatched")
        }
        return dispatched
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

    fun extractSnapshotNodes(root: AccessibilityNodeInfo?, maxNodes: Int = 800): List<UiSnapshotNode> {
        if (root == null) return emptyList()
        runCatching { root.refresh() }
        val nodes = mutableListOf<UiSnapshotNode>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty() && nodes.size < maxNodes) {
            val node = queue.removeFirst()
            nodes.add(
                UiSnapshotNode(
                    viewId = node.viewIdResourceName?.substringAfter("/") ?: "",
                    text = node.text?.toString()?.trim().orEmpty(),
                    contentDescription = node.contentDescription?.toString()?.trim().orEmpty(),
                    className = node.className?.toString().orEmpty(),
                    clickable = node.isClickable,
                    editable = node.isEditable,
                    checkable = node.isCheckable,
                    selected = node.isSelected,
                    scrollable = node.isScrollable,
                    visibleToUser = node.isVisibleToUser
                )
            )
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return nodes
    }

    fun captureRedactedUiSnapshot(root: AccessibilityNodeInfo?, pkgName: String): String {
        val windows = if (root == null) {
            emptyList()
        } else {
            listOf(
                UiSnapshotWindow(
                    packageName = pkgName,
                    layer = 0,
                    active = true,
                    nodes = extractSnapshotNodes(root)
                )
            )
        }
        return UiSnapshotFormatter.format(pkgName, windows).text
    }
}
