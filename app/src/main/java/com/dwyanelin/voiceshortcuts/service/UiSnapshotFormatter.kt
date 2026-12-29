package com.dwyanelin.voiceshortcuts.service

data class UiSnapshotNode(
    val viewId: String = "",
    val text: String = "",
    val contentDescription: String = "",
    val className: String = "",
    val clickable: Boolean = false,
    val editable: Boolean = false,
    val checkable: Boolean = false,
    val selected: Boolean = false,
    val visibleToUser: Boolean = true
)

data class UiSnapshotWindow(
    val packageName: String,
    val layer: Int = 0,
    val active: Boolean = true,
    val nodes: List<UiSnapshotNode> = emptyList()
)

data class UiSnapshotReport(
    val text: String,
    val nodeCount: Int,
    val windowCount: Int
)

/**
 * Formats multi-window Accessibility node snapshots with privacy redaction (> 24 chars),
 * prioritizing topmost dialogs/bottom sheets and stripping non-interactive layout wrappers.
 */
object UiSnapshotFormatter {

    private const val MAX_REDACT_LEN = 24
    private const val REDACT_PREFIX_LEN = 12
    private const val DEFAULT_MAX_LINES = 180

    private val interactiveWidgetClasses = setOf(
        "SeekBar",
        "Switch",
        "CheckBox",
        "RadioButton",
        "EditText",
        "Button",
        "ImageButton",
        "ToggleButton",
        "Spinner"
    )

    private val notableClassLabels = setOf(
        "SeekBar",
        "Switch",
        "CheckBox",
        "RadioButton",
        "EditText"
    )

    fun format(packageName: String, windows: List<UiSnapshotWindow>, maxLines: Int = DEFAULT_MAX_LINES): UiSnapshotReport {
        if (windows.isEmpty()) {
            return UiSnapshotReport(
                text = "無法讀取目前畫面元件（pkg=$packageName，windows=0）",
                nodeCount = 0,
                windowCount = 0
            )
        }

        val lines = mutableListOf("=== 語音捷徑 UI Snapshot ($packageName) ===")
        var totalCaptured = 0
        var truncated = false

        for ((index, window) in windows.withIndex()) {
            if (lines.size >= maxLines) {
                truncated = true
                break
            }
            val selectedNodes = selectWindowNodes(window.nodes)
            if (windows.size > 1) {
                lines.add(
                    "--- Window #${index + 1} (active=${window.active}, layer=${window.layer}, " +
                        "nodes=${selectedNodes.size}/${window.nodes.size}) ---"
                )
            }
            for (node in selectedNodes) {
                if (lines.size >= maxLines) {
                    truncated = true
                    break
                }
                lines.add(formatNodeLine(node))
                totalCaptured++
            }
        }

        if (totalCaptured == 0) {
            val totalRaw = windows.sumOf { it.nodes.size }
            lines.add("(未擷取到可讀取元件；windows=${windows.size}, rawNodes=$totalRaw)")
        } else if (truncated) {
            lines.add("... (已達上限 $maxLines 行)")
        }

        return UiSnapshotReport(
            text = lines.joinToString("\n"),
            nodeCount = totalCaptured,
            windowCount = windows.size
        )
    }

    private fun selectWindowNodes(nodes: List<UiSnapshotNode>): List<UiSnapshotNode> {
        val visibleInformative = nodes.filter { it.visibleToUser && isInformative(it) }
        if (visibleInformative.isNotEmpty()) return visibleInformative

        // Modal bottom sheets or animated overlays can temporarily report visibleToUser=false.
        val hiddenInformative = nodes.filter { isInformative(it) }
        if (hiddenInformative.isNotEmpty()) return hiddenInformative

        return nodes.filter { it.viewId.isNotBlank() }
    }

    private fun isInformative(node: UiSnapshotNode): Boolean {
        val shortClass = node.className.substringAfterLast(".")
        return node.text.isNotBlank() ||
            node.contentDescription.isNotBlank() ||
            node.clickable ||
            node.editable ||
            node.checkable ||
            node.selected ||
            shortClass in interactiveWidgetClasses
    }

    private fun formatNodeLine(node: UiSnapshotNode): String {
        val shortClass = node.className.substringAfterLast(".")
        val flags = buildString {
            if (node.clickable) append("C")
            if (node.editable) append("E")
            if (node.checkable) append("K")
            if (node.selected) append("S")
            if (!node.visibleToUser) append("H")
        }
        val safeText = redactIfPrivate(node.text.trim())
        val safeDesc = redactIfPrivate(node.contentDescription.trim())
        val classSuffix = if (shortClass in notableClassLabels) " | cls=$shortClass" else ""
        return "[$flags] id=${node.viewId} | txt=$safeText | desc=$safeDesc$classSuffix"
    }

    internal fun redactIfPrivate(raw: String): String {
        if (raw.length <= MAX_REDACT_LEN) return raw.replace("\n", " ")
        return "${raw.take(REDACT_PREFIX_LEN)}…(len=${raw.length})"
    }
}
