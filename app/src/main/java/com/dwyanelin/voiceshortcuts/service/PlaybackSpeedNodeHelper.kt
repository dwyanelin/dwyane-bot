package com.dwyanelin.voiceshortcuts.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.dwyanelin.voiceshortcuts.domain.nlu.PlaybackSpeedIntentParser
import kotlin.math.abs

/**
 * Accessibility tree inspection and speed-selection helper for YouTube / RVX Video
 * and YouTube Music / RVX Music playback speed dialogs (supporting both classic speed lists,
 * RVX custom dialogs, and modern YouTube speed preset chips / SeekBars).
 */
object PlaybackSpeedNodeHelper {

    private data class SpeedOptionCandidate(
        val node: AccessibilityNodeInfo,
        val speed: Double,
        val label: String,
        val isSelected: Boolean
    )

    fun isSpeedSelectorDialogVisible(root: AccessibilityNodeInfo?): Boolean {
        if (root == null) return false
        val candidates = collectSpeedOptionCandidates(root)
        val distinctSpeeds = candidates.map { it.speed }.distinct()
        if (distinctSpeeds.size >= 2) return true
        return findSpeedSeekBar(root) != null && hasSpeedDialogTitle(root)
    }

    fun readSpeedFromNode(node: AccessibilityNodeInfo?): Double? {
        if (node == null) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(node)
        var visited = 0
        while (queue.isNotEmpty() && visited < 12) {
            val current = queue.removeFirst()
            visited++
            val text = current.text?.toString().orEmpty()
            val desc = current.contentDescription?.toString().orEmpty()
            PlaybackSpeedIntentParser.extractSpeedFromNodeText(text)?.let { return it }
            PlaybackSpeedIntentParser.extractSpeedFromNodeText(desc)?.let { return it }
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
    }

    /**
     * Attempts to apply [speedSpec] (`"set:1.5"`, `"faster"`, `"slower"`) on the visible speed dialog.
     * Returns the applied speed value on success, or `null` if the dialog/option is not ready yet.
     */
    fun selectPlaybackSpeed(
        service: AccessibilityService,
        root: AccessibilityNodeInfo?,
        speedSpec: String,
        rememberedCurrentSpeed: Double?,
        allowNearestFallback: Boolean = false
    ): Double? {
        if (root == null || !isSpeedSelectorDialogVisible(root)) return null

        val candidates = collectSpeedOptionCandidates(root)
        val detectedCurrent = candidates.firstOrNull { it.isSelected }?.speed
            ?: detectUniqueCheckmarkRowSpeed(candidates)
            ?: rememberedCurrentSpeed
        val availableSpeeds = candidates.map { it.speed }

        val targetFromOptions = PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
            speedSpec = speedSpec,
            availableSpeeds = availableSpeeds,
            currentSpeed = detectedCurrent,
            allowNearestFallback = allowNearestFallback
        )
        if (targetFromOptions != null) {
            val matchedNode = candidates.firstOrNull { candidate ->
                abs(candidate.speed - targetFromOptions) < 0.015
            }?.node
            if (matchedNode != null && AccessibilityNodeMatcher.clickNodeOrAncestor(service, matchedNode)) {
                return targetFromOptions
            }
        }

        val fallbackTarget = resolveTargetSpeed(speedSpec, detectedCurrent) ?: return null
        val seekBar = findSpeedSeekBar(root)
        if (seekBar != null && applySpeedViaSeekBar(seekBar, fallbackTarget)) {
            return fallbackTarget
        }
        return null
    }

    /**
     * YouTube / RVX speed bottom sheets often render the active checkmark as a plain visible
     * `ImageView` without `isSelected`/`isChecked`/`viewId`/`contentDescription`. When exactly one
     * candidate row contains a visible `ImageView`, it reliably identifies the active speed.
     */
    private fun detectUniqueCheckmarkRowSpeed(candidates: List<SpeedOptionCandidate>): Double? {
        val rect = Rect()
        val rowsWithVisibleIcon = candidates.filter { candidate ->
            hasVisibleImageSibling(candidate.node.parent, rect)
        }
        return rowsWithVisibleIcon.singleOrNull()?.speed
    }

    private fun hasVisibleImageSibling(container: AccessibilityNodeInfo?, rect: Rect): Boolean {
        if (container == null) return false
        return (0 until container.childCount)
            .mapNotNull { container.getChild(it) }
            .any { child ->
                if (!child.isVisibleToUser) return@any false
                val cls = child.className?.toString().orEmpty()
                if (!cls.contains("ImageView") && !cls.contains("ImageButton")) return@any false
                child.getBoundsInScreen(rect)
                rect.width() > 0 && rect.height() > 0
            }
    }

    private fun resolveTargetSpeed(speedSpec: String, currentSpeed: Double?): Double? = when {
        speedSpec.startsWith(PlaybackSpeedIntentParser.SPEC_SET_PREFIX) ->
            speedSpec.removePrefix(PlaybackSpeedIntentParser.SPEC_SET_PREFIX).toDoubleOrNull()
        speedSpec == PlaybackSpeedIntentParser.SPEC_FASTER ->
            PlaybackSpeedIntentParser.computeNextRelativeSpeed(currentSpeed, faster = true)
        speedSpec == PlaybackSpeedIntentParser.SPEC_SLOWER ->
            PlaybackSpeedIntentParser.computeNextRelativeSpeed(currentSpeed, faster = false)
        else -> null
    }

    private fun collectSpeedOptionCandidates(root: AccessibilityNodeInfo): List<SpeedOptionCandidate> {
        val results = mutableListOf<SpeedOptionCandidate>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            if (isExcludedChromeView(viewId)) continue

            toSpeedOptionCandidate(node)?.let { results.add(it) }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return results
    }

    private fun toSpeedOptionCandidate(node: AccessibilityNodeInfo): SpeedOptionCandidate? {
        if (!node.isVisibleToUser || node.isEditable) return null
        val rawLabel = extractCandidateLabel(node)
        if (rawLabel.isEmpty() || rawLabel.length > 24) return null
        val parsed = PlaybackSpeedIntentParser.extractSpeedFromNodeText(rawLabel) ?: return null
        if (!PlaybackSpeedIntentParser.matchesTargetSpeedLabel(rawLabel, parsed)) return null
        val selected = isNodeSelectedOrChecked(node) ||
            isNodeSelectedOrChecked(node.parent) ||
            hasSelectedIndicatorSibling(node.parent)
        return SpeedOptionCandidate(node, parsed, rawLabel, selected)
    }

    private fun hasSelectedIndicatorSibling(container: AccessibilityNodeInfo?): Boolean {
        if (container == null) return false
        return (0 until container.childCount)
            .mapNotNull { container.getChild(it) }
            .filter { it.isVisibleToUser }
            .any { isSelectedIndicatorNode(it) }
    }

    private fun isSelectedIndicatorNode(node: AccessibilityNodeInfo): Boolean {
        if (isNodeSelectedOrChecked(node)) return true
        val id = node.viewIdResourceName?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        return id.contains("check") ||
            id.contains("selected") ||
            desc.contains("已選取") ||
            desc.contains("目前") ||
            desc.contains("selected") ||
            desc.contains("checked")
    }

    private fun isNodeSelectedOrChecked(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        if (node.isSelected) return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            node.checked == AccessibilityNodeInfo.CHECKED_STATE_TRUE
        } else {
            // AccessibilityNodeInfo.getChecked() was added in API 36; API 28-35 must read isChecked.
            @Suppress("DEPRECATION")
            node.isChecked
        }
    }

    private fun extractCandidateLabel(node: AccessibilityNodeInfo): String {
        val text = node.text?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) return text
        return node.contentDescription?.toString()?.trim().orEmpty()
    }

    private fun isExcludedChromeView(viewId: String): Boolean = viewId.contains("mini_player") ||
        viewId.contains("miniplayer") ||
        viewId.contains("pivot_bar") ||
        viewId.contains("toolbar") ||
        viewId.contains("search")

    private fun hasSpeedDialogTitle(root: AccessibilityNodeInfo): Boolean {
        val keywords = listOf("播放速度", "playback speed")
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser) {
                val combined = "${node.text?.toString().orEmpty()} ${node.contentDescription?.toString().orEmpty()}".lowercase()
                if (keywords.any { combined.contains(it) }) return true
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return false
    }

    private fun findSpeedSeekBar(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.addLast(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isVisibleToUser && node.className?.toString()?.contains("SeekBar") == true) {
                val range = node.rangeInfo
                if (range != null && range.max > range.min) {
                    return node
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
    }

    private fun applySpeedViaSeekBar(seekBar: AccessibilityNodeInfo, targetSpeed: Double): Boolean {
        val range = seekBar.rangeInfo ?: return false
        val targetFloat = targetSpeed.toFloat()
        val progress = when {
            range.min in 0.1f..0.5f && range.max in 1.5f..5.0f ->
                targetFloat.coerceIn(range.min, range.max)
            abs(range.min) < 0.01f && range.max >= 10f -> {
                val normalized = ((targetFloat - 0.25f) / 1.75f).coerceIn(0f, 1f)
                range.min + (range.max - range.min) * normalized
            }
            else -> return false
        }
        val args = Bundle().apply {
            putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, progress)
        }
        return seekBar.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id, args)
    }
}
