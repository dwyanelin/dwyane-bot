package com.dwyanelin.voiceshortcuts.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.dwyanelin.voiceshortcuts.BuildConfig
import com.dwyanelin.voiceshortcuts.domain.automation.AppWorkflowRecipes
import com.dwyanelin.voiceshortcuts.domain.automation.MultiStepUiWorkflow
import com.dwyanelin.voiceshortcuts.domain.automation.UiStepAction
import com.dwyanelin.voiceshortcuts.domain.automation.UiStepRule
import com.dwyanelin.voiceshortcuts.domain.nlu.PlaybackSpeedIntentParser

class UiAutomationAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeWorkflow: MultiStepUiWorkflow? = null
    private var currentStepIndex = 0
    private var stepStartedAtMs = 0L
    private var nextAllowedStepAtMs = 0L
    private var backRecoveryCount = 0
    private var lastBackPressedAtMs = 0L
    private var relaunchedOnceAfterBack = false
    private var stepScrollAttempts = 0
    private var lastScrollAtMs = 0L
    private var workflowRememberedSpeed: Double? = null
    private var lastAppliedSpeedLabel: String? = null

    private val workflowTick = object : Runnable {
        override fun run() {
            if (activeWorkflow != null) {
                advanceActiveWorkflow()
                if (activeWorkflow != null) {
                    mainHandler.postDelayed(this, 350L)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        lastObservedForegroundPackage = pkg
        if (PlaybackSpeedIntentParser.isSupportedSpeedPackage(pkg)) {
            lastObservedMediaPackage = pkg
        }

        if (activeWorkflow == null) {
            val queuedWorkflow = AssistantRuntimeBus.consumeMultiStepWorkflowIfValid(pkg)
            if (queuedWorkflow != null) {
                startWorkflow(queuedWorkflow)
                return
            }
        } else if (activeWorkflow?.targetPackage == pkg) {
            advanceActiveWorkflow()
            return
        }

        handleLegacySingleStepTask(pkg)
    }

    fun scheduleUiSnapshotCapture(delayMs: Long = 5_000L) {
        mainHandler.postDelayed({
            val (pkg, snapshotWindows) = collectSnapshotWindows()
            val report = UiSnapshotFormatter.format(pkg, snapshotWindows)
                .copy(capturedAtEpochMs = System.currentTimeMillis())
            AssistantRuntimeBus.updateLastUiSnapshot(report)
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            runCatching {
                clipboard?.setPrimaryClip(ClipData.newPlainText("plain text", report.text))
            }
            val feedback = if (report.nodeCount > 0) {
                "已擷取 $pkg 畫面元件（${report.nodeCount} 個元件／${report.windowCount} 個視窗），回設定頁可檢視／複製／分享"
            } else {
                "已嘗試擷取 $pkg，但未讀到可存取元件（可於設定頁檢視診斷資訊）"
            }
            AssistantRuntimeBus.showSnackbar(feedback)
            AssistantRuntimeBus.speakIfEnabled("已擷取目前畫面元件結構")
        }, delayMs)
    }

    private fun collectSnapshotWindows(): Pair<String, List<UiSnapshotWindow>> {
        val selfPkg = applicationContext.packageName
        val candidateWindows = windows.orEmpty()
            .filter {
                it.type != AccessibilityWindowInfo.TYPE_INPUT_METHOD &&
                    it.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
            }
            .sortedWith(
                compareByDescending<AccessibilityWindowInfo> { it.isActive }
                    .thenByDescending { it.layer }
            )

        val extracted = candidateWindows.mapNotNull { window ->
            val root = window.root
            val pkg = root?.packageName?.toString().orEmpty()
            if (root != null && pkg.isNotBlank()) {
                window.id to UiSnapshotWindow(
                    packageName = pkg,
                    layer = window.layer,
                    active = window.isActive,
                    nodes = AccessibilityNodeMatcher.extractSnapshotNodes(root)
                )
            } else {
                null
            }
        }.toMutableList()

        val activeRoot = rootInActiveWindow
        val activePkg = activeRoot?.packageName?.toString().orEmpty()
        if (activeRoot != null && activePkg.isNotBlank() &&
            extracted.none { it.first == activeRoot.windowId }
        ) {
            extracted.add(
                0,
                activeRoot.windowId to UiSnapshotWindow(
                    packageName = activePkg,
                    layer = Int.MAX_VALUE,
                    active = true,
                    nodes = AccessibilityNodeMatcher.extractSnapshotNodes(activeRoot)
                )
            )
        }

        val targetPkg = extracted.firstOrNull {
            it.second.packageName != selfPkg && it.second.packageName != "com.android.systemui"
        }?.second?.packageName
            ?: extracted.firstOrNull()?.second?.packageName
            ?: lastObservedForegroundPackage
            ?: "unknown"

        val matchingWindows = extracted
            .map { it.second }
            .filter { it.packageName == targetPkg }
            .ifEmpty { extracted.map { it.second }.filter { it.packageName != selfPkg } }
        return targetPkg to matchingWindows
    }

    private fun collectWorkflowRoots(targetPackage: String): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        val seenWindowIds = HashSet<Int>()

        val sortedWindows = windows.orEmpty()
            .filter {
                it.type != AccessibilityWindowInfo.TYPE_INPUT_METHOD &&
                    it.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
            }
            .sortedWith(
                compareByDescending<AccessibilityWindowInfo> { it.isActive }
                    .thenByDescending { it.layer }
            )

        for (window in sortedWindows) {
            val root = window.root ?: continue
            if (root.packageName?.toString() == targetPackage && seenWindowIds.add(window.id)) {
                result.add(root)
            }
        }

        val activeRoot = rootInActiveWindow
        if (activeRoot != null &&
            activeRoot.packageName?.toString() == targetPackage &&
            seenWindowIds.add(activeRoot.windowId)
        ) {
            result.add(0, activeRoot)
        }
        return result
    }

    private fun startWorkflow(workflow: MultiStepUiWorkflow) {
        activeWorkflow = workflow
        currentStepIndex = 0
        backRecoveryCount = 0
        lastBackPressedAtMs = 0L
        relaunchedOnceAfterBack = false
        stepScrollAttempts = 0
        lastScrollAtMs = 0L
        workflowRememberedSpeed = null
        lastAppliedSpeedLabel = null
        stepStartedAtMs = System.currentTimeMillis()
        val initialDelayMs = when {
            workflow.steps.firstOrNull()?.action == UiStepAction.CLICK_TOP_RIGHT_HEADER_BUTTON -> 1_100L
            workflow.steps.lastOrNull()?.action == UiStepAction.SELECT_PLAYBACK_SPEED -> 250L
            else -> 450L
        }
        nextAllowedStepAtMs = stepStartedAtMs + initialDelayMs
        if (BuildConfig.DEBUG) {
            Log.d(
                TAG,
                "startWorkflow id=${workflow.id} pkg=${workflow.targetPackage} " +
                    "steps=${workflow.steps.map { it.stepId }} initialDelayMs=$initialDelayMs"
            )
        }
        AssistantRuntimeBus.updateStatusBanner("開始執行自動化：${workflow.label}")
        mainHandler.removeCallbacks(workflowTick)
        mainHandler.postDelayed(workflowTick, initialDelayMs)
    }

    private fun advanceActiveWorkflow() {
        val workflow = activeWorkflow ?: return
        val now = System.currentTimeMillis()
        if (now > workflow.expiresAtEpochMs) {
            finishWorkflow(succeeded = false, reason = "${workflow.label} 執行逾時，已安全停止")
            return
        }
        if (now < nextAllowedStepAtMs) return

        val step = workflow.steps.getOrNull(currentStepIndex) ?: run {
            finishWorkflow(succeeded = true, reason = "已完成：${workflow.label}")
            return
        }

        val roots = collectWorkflowRoots(workflow.targetPackage)
        if (roots.isEmpty()) {
            if (BuildConfig.DEBUG) {
                Log.d(
                    TAG,
                    "tick step=${step.stepId} no matching window roots for ${workflow.targetPackage} " +
                        "(activePkg=${rootInActiveWindow?.packageName})"
                )
            }
            if (rootInActiveWindow != null) {
                relaunchTargetIfExitedByBack(workflow, now)
            }
            return
        }

        if (trySkipToReadyNextStep(roots, workflow, step, now)) return

        val stepSucceeded = roots.any { candidateRoot ->
            executeStep(candidateRoot, roots, workflow.targetPackage, step)
        }
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "tick step=${step.stepId} action=${step.action} succeeded=$stepSucceeded")
        }
        if (stepSucceeded) {
            advanceToNextStep(workflow, step, now)
            return
        }

        if (tryScrollMenuForStep(roots, step, now)) return

        if (tryBackRecovery(workflow, now)) return

        if (now - stepStartedAtMs > step.maxWaitMs) {
            if (step.optional) {
                currentStepIndex++
                stepScrollAttempts = 0
                lastScrollAtMs = 0L
                stepStartedAtMs = now
                nextAllowedStepAtMs = now + 200L
            } else {
                finishWorkflow(
                    succeeded = false,
                    reason = "步驟「${step.description}」未找到對應按鈕（可至設定頁擷取畫面元件對齊）"
                )
            }
        }
    }

    private fun advanceToNextStep(workflow: MultiStepUiWorkflow, completedStep: UiStepRule, now: Long) {
        currentStepIndex++
        backRecoveryCount = 0
        stepScrollAttempts = 0
        lastScrollAtMs = 0L
        stepStartedAtMs = now
        nextAllowedStepAtMs = now + completedStep.settleDelayMs
        if (currentStepIndex >= workflow.steps.size) {
            val doneMsg = lastAppliedSpeedLabel?.let { "已將播放速度調整為 $it" }
                ?: "已完成：${workflow.label}"
            finishWorkflow(succeeded = true, reason = doneMsg)
        } else {
            val next = workflow.steps[currentStepIndex]
            AssistantRuntimeBus.updateStatusBanner(
                "步驟 ${currentStepIndex + 1}/${workflow.steps.size}：${next.description}"
            )
        }
    }

    private fun trySkipToReadyNextStep(
        roots: List<AccessibilityNodeInfo>,
        workflow: MultiStepUiWorkflow,
        currentStep: UiStepRule,
        now: Long
    ): Boolean {
        val isClickStep = currentStep.action == UiStepAction.CLICK_NODE ||
            currentStep.action == UiStepAction.CLICK_OPTIONAL
        if (!isClickStep) return false

        val speedStepIndex = workflow.steps.indexOfFirst { it.action == UiStepAction.SELECT_PLAYBACK_SPEED }
        if (speedStepIndex > currentStepIndex &&
            roots.any { PlaybackSpeedNodeHelper.isSpeedSelectorDialogVisible(it) }
        ) {
            currentStepIndex = speedStepIndex
            backRecoveryCount = 0
            stepScrollAttempts = 0
            lastScrollAtMs = 0L
            stepStartedAtMs = now
            nextAllowedStepAtMs = now + 120L
            AssistantRuntimeBus.updateStatusBanner("已進入倍速選單，正在套用速度…")
            return true
        }

        val readyAheadIndex = findReadyOptionalChainStep(roots, workflow, currentStep)
        if (readyAheadIndex != null) {
            val targetStep = workflow.steps[readyAheadIndex]
            currentStepIndex = readyAheadIndex
            backRecoveryCount = 0
            stepScrollAttempts = 0
            lastScrollAtMs = 0L
            stepStartedAtMs = now
            nextAllowedStepAtMs = now + 150L
            AssistantRuntimeBus.updateStatusBanner("已就位，直接執行：${targetStep.description}")
            return true
        }

        val nextStep = workflow.steps.getOrNull(currentStepIndex + 1) ?: return false

        val nextReady = when {
            nextStep.action == UiStepAction.INPUT_TEXT ->
                roots.any { AccessibilityNodeMatcher.findStrictEditableNode(it, nextStep) != null }
            currentStep.action == UiStepAction.CLICK_OPTIONAL &&
                nextStep.action == UiStepAction.CLICK_NODE ->
                roots.any { AccessibilityNodeMatcher.findMatchingNode(it, nextStep) != null }
            else -> false
        }
        if (!nextReady) return false

        currentStepIndex++
        backRecoveryCount = 0
        stepScrollAttempts = 0
        lastScrollAtMs = 0L
        stepStartedAtMs = now
        nextAllowedStepAtMs = now + 150L
        AssistantRuntimeBus.updateStatusBanner("已就位，直接執行：${nextStep.description}")
        return true
    }

    private fun findReadyOptionalChainStep(
        roots: List<AccessibilityNodeInfo>,
        workflow: MultiStepUiWorkflow,
        currentStep: UiStepRule
    ): Int? {
        if (currentStep.action != UiStepAction.CLICK_OPTIONAL) return null
        val isPreControlStep = currentStep.stepId == "speed_expand_mini_player" ||
            currentStep.stepId == "speed_reveal_video_controls"
        if (!isPreControlStep) return null

        // Never skip expanding the mini-player while the bottom mini-player or nav bar is visible;
        // home/search cards contain their own 3-dot buttons that would otherwise cause false skips.
        val miniPlayerVisible = roots.any { AccessibilityNodeMatcher.hasVisibleMiniPlayerOrBottomNav(it) }
        if (currentStep.stepId == "speed_expand_mini_player" && miniPlayerVisible) {
            return null
        }

        val isMusic = AppWorkflowRecipes.isYouTubeMusicFamily(workflow.targetPackage)
        val headerMaxTopPx = (resources.displayMetrics.heightPixels * 0.22f).toInt()

        for (idx in (currentStepIndex + 1) until workflow.steps.size) {
            val candidate = workflow.steps[idx]
            val isDirectOrMenuStep = candidate.stepId == "speed_tap_rvx_direct_button" ||
                candidate.stepId == "speed_tap_player_settings" ||
                candidate.stepId == "speed_tap_menu_row"
            if (!isDirectOrMenuStep) continue
            val matched = if (isMusic && candidate.stepId == "speed_tap_player_settings") {
                roots.any {
                    AccessibilityNodeMatcher.findHeaderMatchingNode(it, candidate, headerMaxTopPx) != null ||
                        (!miniPlayerVisible && findMusicPlayerHeaderFallback(it) != null)
                }
            } else {
                roots.any { AccessibilityNodeMatcher.findMatchingNode(it, candidate) != null }
            }
            if (matched) return idx
        }
        return null
    }

    private fun findMusicPlayerHeaderFallback(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val dm = resources.displayMetrics
        return AccessibilityNodeMatcher.findPlayerTopRightButton(root, dm.widthPixels, dm.heightPixels)
    }

    private fun tryScrollMenuForStep(roots: List<AccessibilityNodeInfo>, step: UiStepRule, now: Long): Boolean {
        val allowMenuScroll = step.stepId == "speed_tap_menu_row"
        val allowSpeedListScroll = step.action == UiStepAction.SELECT_PLAYBACK_SPEED &&
            roots.any { PlaybackSpeedNodeHelper.isSpeedSelectorDialogVisible(it) }
        if (!allowMenuScroll && !allowSpeedListScroll) return false
        if (stepScrollAttempts >= MAX_MENU_SCROLL_ATTEMPTS) return false
        if (now - stepStartedAtMs < 350L || now - lastScrollAtMs < 550L) return false
        if (allowMenuScroll &&
            roots.none { AccessibilityNodeMatcher.isOverflowMenuReadyForScroll(it) } &&
            now - stepStartedAtMs < 1_300L
        ) {
            return false
        }

        val scrolled = roots.any { root -> AccessibilityNodeMatcher.scrollMenuForward(this, root) }
        if (!scrolled) return false

        stepScrollAttempts++
        lastScrollAtMs = now
        nextAllowedStepAtMs = now + 450L
        val msg = if (allowMenuScroll) {
            "正在捲動選單尋找「播放速度」…"
        } else {
            "正在捲動倍速清單尋找目標速度…"
        }
        AssistantRuntimeBus.updateStatusBanner(msg)
        return true
    }

    private fun tryBackRecovery(workflow: MultiStepUiWorkflow, now: Long): Boolean {
        if (currentStepIndex != 0 || workflow.maxBackRecoveries <= 0) return false
        if (backRecoveryCount >= workflow.maxBackRecoveries) return false
        if (now - stepStartedAtMs < 1_400L || now - lastBackPressedAtMs < 1_100L) return false

        backRecoveryCount++
        lastBackPressedAtMs = now
        stepStartedAtMs = now
        nextAllowedStepAtMs = now + 750L
        AssistantRuntimeBus.updateStatusBanner("畫面不在首頁，自動返回中（第 $backRecoveryCount 次）…")
        performGlobalAction(GLOBAL_ACTION_BACK)
        return true
    }

    private fun relaunchTargetIfExitedByBack(workflow: MultiStepUiWorkflow, now: Long) {
        if (backRecoveryCount <= 0 || relaunchedOnceAfterBack) return
        relaunchedOnceAfterBack = true
        stepStartedAtMs = now
        nextAllowedStepAtMs = now + 900L
        val launchIntent = packageManager.getLaunchIntentForPackage(workflow.targetPackage) ?: return
        launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(launchIntent) }
    }

    private fun executeStep(
        root: AccessibilityNodeInfo,
        allRoots: List<AccessibilityNodeInfo>,
        targetPackage: String,
        step: UiStepRule
    ): Boolean {
        return when (step.action) {
            UiStepAction.CLICK_NODE,
            UiStepAction.CLICK_OPTIONAL -> {
                val target = resolveClickableTarget(root, allRoots, targetPackage, step) ?: return false
                if (step.stepId == "speed_tap_rvx_direct_button" || step.stepId == "speed_tap_menu_row") {
                    PlaybackSpeedNodeHelper.readSpeedFromNode(target)?.let { detected ->
                        workflowRememberedSpeed = detected
                    }
                }
                AccessibilityNodeMatcher.clickNodeOrAncestor(this, target)
            }
            UiStepAction.INPUT_TEXT -> {
                val payload = step.textPayload ?: return false
                val editable = AccessibilityNodeMatcher.findEditableNode(root, step) ?: return false
                AccessibilityNodeMatcher.injectText(editable, payload)
            }
            UiStepAction.SUBMIT_SEARCH -> {
                AccessibilityNodeMatcher.submitImeOrClick(this, root, step)
            }
            UiStepAction.CLICK_RESULT_TEXT -> {
                val needle = step.textPayload ?: return false
                val target = AccessibilityNodeMatcher.findResultNodeByText(root, needle) ?: return false
                AccessibilityNodeMatcher.clickNodeOrAncestor(this, target)
            }
            UiStepAction.CLICK_TOP_RIGHT_HEADER_BUTTON -> {
                val dm = resources.displayMetrics
                val target = AccessibilityNodeMatcher.findTopRightHeaderButton(
                    root = root,
                    containerIdHints = step.viewIdHints,
                    screenWidth = dm.widthPixels,
                    screenHeight = dm.heightPixels
                ) ?: return false
                AccessibilityNodeMatcher.tapNodeBounds(this, target)
            }
            UiStepAction.CLICK_OVERLAY_ROW -> {
                val rowIdx = step.textPayload?.toIntOrNull() ?: return false
                val dm = resources.displayMetrics
                val target = AccessibilityNodeMatcher.findOverlayDropdownRow(
                    root = root,
                    rowIndex = rowIdx,
                    screenWidth = dm.widthPixels,
                    screenHeight = dm.heightPixels
                ) ?: return false
                AccessibilityNodeMatcher.tapNodeBounds(this, target)
            }
            UiStepAction.SELECT_PLAYBACK_SPEED -> {
                val speedSpec = step.textPayload ?: return false
                val allowNearest = stepScrollAttempts > 0 || (System.currentTimeMillis() - stepStartedAtMs >= 900L)
                val applied = PlaybackSpeedNodeHelper.selectPlaybackSpeed(
                    service = this,
                    root = root,
                    speedSpec = speedSpec,
                    rememberedCurrentSpeed = workflowRememberedSpeed,
                    allowNearestFallback = allowNearest
                ) ?: return false
                lastAppliedSpeedLabel = PlaybackSpeedIntentParser.formatSpeedLabel(applied)
                true
            }
        }
    }

    private fun resolveClickableTarget(
        root: AccessibilityNodeInfo,
        allRoots: List<AccessibilityNodeInfo>,
        targetPackage: String,
        step: UiStepRule
    ): AccessibilityNodeInfo? {
        val isMusicPlayerMenu = step.stepId == "speed_tap_player_settings" &&
            AppWorkflowRecipes.isYouTubeMusicFamily(targetPackage)
        if (isMusicPlayerMenu) {
            if (allRoots.any { AccessibilityNodeMatcher.hasVisibleMiniPlayerOrBottomNav(it) }) {
                return null
            }
            val maxTopPx = (resources.displayMetrics.heightPixels * 0.22f).toInt()
            val headerMatch = AccessibilityNodeMatcher.findHeaderMatchingNode(root, step, maxTopPx)
            if (headerMatch != null) return headerMatch
            if (System.currentTimeMillis() - stepStartedAtMs >= 450L) {
                return findMusicPlayerHeaderFallback(root)
            }
            return null
        }

        return AccessibilityNodeMatcher.findMatchingNode(root, step)
            ?: step.textPayload
                ?.takeIf {
                    step.action == UiStepAction.CLICK_NODE &&
                        System.currentTimeMillis() - stepStartedAtMs >= 2_200L
                }
                ?.let { AccessibilityNodeMatcher.findResultNodeByText(root, it) }
    }

    private fun finishWorkflow(succeeded: Boolean, reason: String) {
        activeWorkflow = null
        currentStepIndex = 0
        backRecoveryCount = 0
        lastBackPressedAtMs = 0L
        relaunchedOnceAfterBack = false
        stepScrollAttempts = 0
        lastScrollAtMs = 0L
        workflowRememberedSpeed = null
        lastAppliedSpeedLabel = null
        mainHandler.removeCallbacks(workflowTick)
        AssistantRuntimeBus.updateStatusBanner(reason)
        if (succeeded) {
            AssistantRuntimeBus.speakIfEnabled(reason)
        }
    }

    private fun handleLegacySingleStepTask(pkg: String) {
        val task = AssistantRuntimeBus.consumeUiAutomationIfValid(pkg) ?: return
        val root = rootInActiveWindow ?: return

        val textToInject = task.searchQuery ?: task.inputText
        if (textToInject != null) {
            val editable = AccessibilityNodeMatcher.findEditableNode(
                root,
                UiStepRule(
                    stepId = "legacy_input",
                    description = "",
                    action = UiStepAction.INPUT_TEXT
                )
            )
            if (editable != null) {
                AccessibilityNodeMatcher.injectText(editable, textToInject)
            }
            return
        }

        if (task.autoSubmit) {
            findPlayButtonNode(root)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
    }

    private fun findPlayButtonNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        val text = node.text?.toString()?.lowercase().orEmpty()
        val playLabels = listOf("播放", "play", "隨機播放", "shuffle")
        val matchesPlay = playLabels.any { desc == it || text == it || desc.startsWith("$it ") }
        if (matchesPlay && node.isClickable) return node

        for (i in 0 until node.childCount) {
            val found = findPlayButtonNode(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    companion object {
        private const val TAG = "UiAutomationA11y"
        private const val MAX_MENU_SCROLL_ATTEMPTS = 3

        @Volatile
        private var instance: UiAutomationAccessibilityService? = null

        @Volatile
        private var lastObservedForegroundPackage: String? = null

        @Volatile
        private var lastObservedMediaPackage: String? = null

        fun currentForegroundPackage(): String? = instance?.rootInActiveWindow?.packageName?.toString() ?: lastObservedForegroundPackage

        fun lastObservedMediaPackage(): String? = lastObservedMediaPackage

        fun triggerQueuedWorkflowIfForeground(packageName: String): Boolean {
            val service = instance ?: return false
            service.mainHandler.post {
                val currentPkg = service.rootInActiveWindow?.packageName?.toString()
                    ?: lastObservedForegroundPackage
                if (currentPkg == packageName) {
                    val queued = AssistantRuntimeBus.consumeMultiStepWorkflowIfValid(packageName)
                    if (queued != null) {
                        service.startWorkflow(queued)
                    }
                }
            }
            return true
        }

        fun requestDelayedUiSnapshot(): Boolean {
            val service = instance ?: return false
            service.scheduleUiSnapshotCapture(5_000L)
            return true
        }
    }
}
