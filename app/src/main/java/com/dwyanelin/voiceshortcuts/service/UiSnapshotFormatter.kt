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
    val scrollable: Boolean = false,
    val visibleToUser: Boolean = true
)

data class UiSnapshotWindow(
    val packageName: String,
    val layer: Int = 0,
    val active: Boolean = true,
    val nodes: List<UiSnapshotNode> = emptyList()
)

data class UiSnapshotReport(
    val packageName: String,
    val text: String,
    val nodeCount: Int,
    val windowCount: Int,
    val capturedAtEpochMs: Long = 0L
)

/**
 * Formats multi-window Accessibility node snapshots with privacy redaction (> 24 chars),
 * prioritizing topmost dialogs/bottom sheets and stripping non-interactive layout wrappers.
 */
object UiSnapshotFormatter {

    private const val MAX_REDACT_LEN = 24
    private const val REDACT_PREFIX_LEN = 12
    private const val DEFAULT_MAX_LINES = 120
    private val controlCharRegex = Regex("""[\u0000-\u001F\u007F]+""")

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
                packageName = packageName,
                text = "無法讀取目前畫面元件（pkg=$packageName，windows=0）",
                nodeCount = 0,
                windowCount = 0
            )
        }

        val bodyLines = mutableListOf<String>()
        var totalCaptured = 0
        var truncated = false
        val bodyLimit = (maxLines - 1).coerceAtLeast(1)

        for ((index, window) in windows.withIndex()) {
            if (bodyLines.size >= bodyLimit) {
                truncated = true
                break
            }
            val selectedNodes = selectWindowNodes(window.nodes)
            if (windows.size > 1) {
                bodyLines.add(
                    "--- Window #${index + 1} (active=${window.active}, layer=${window.layer}, " +
                        "nodes=${selectedNodes.size}/${window.nodes.size}) ---"
                )
            }
            for (node in selectedNodes) {
                if (bodyLines.size >= bodyLimit) {
                    truncated = true
                    break
                }
                bodyLines.add(formatNodeLine(node))
                totalCaptured++
            }
        }

        if (totalCaptured == 0) {
            val totalRaw = windows.sumOf { it.nodes.size }
            bodyLines.add("(未擷取到可讀取元件；windows=${windows.size}, rawNodes=$totalRaw)")
        } else if (truncated) {
            bodyLines.add("... (已達上限 $maxLines 行)")
        }

        val header = "=== 語音捷徑 UI Snapshot ($packageName | $totalCaptured nodes / ${windows.size} win) ==="
        val allLines = listOf(header) + bodyLines

        return UiSnapshotReport(
            packageName = packageName,
            text = allLines.joinToString("\n"),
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
            node.scrollable ||
            shortClass in interactiveWidgetClasses
    }

    private fun formatNodeLine(node: UiSnapshotNode): String {
        val shortClass = node.className.substringAfterLast(".")
        val flags = buildString {
            if (node.clickable) append("C")
            if (node.editable) append("E")
            if (node.checkable) append("K")
            if (node.selected) append("S")
            if (node.scrollable) append("L")
            if (!node.visibleToUser) append("H")
        }
        val safeId = sanitizeControlChars(node.viewId)
        val safeText = redactIfPrivate(node.text)
        val safeDesc = redactIfPrivate(node.contentDescription)
        val classSuffix = if (shortClass in notableClassLabels) " | cls=$shortClass" else ""
        return "[$flags] id=$safeId | txt=$safeText | desc=$safeDesc$classSuffix"
    }

    private fun sanitizeControlChars(raw: String): String = raw.replace(controlCharRegex, " ").trim()

    internal fun redactIfPrivate(raw: String): String {
        val clean = sanitizeControlChars(raw)
        if (clean.length <= MAX_REDACT_LEN) return clean
        return "${clean.take(REDACT_PREFIX_LEN)}…(len=${clean.length})"
    }
}
