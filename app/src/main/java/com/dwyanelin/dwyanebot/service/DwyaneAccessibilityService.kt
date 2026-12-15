package com.dwyanelin.dwyanebot.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.dwyanelin.dwyanebot.BuildConfig
import com.dwyanelin.dwyanebot.domain.automation.MultiStepUiWorkflow
import com.dwyanelin.dwyanebot.domain.automation.UiStepAction
import com.dwyanelin.dwyanebot.domain.automation.UiStepRule

class DwyaneAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeWorkflow: MultiStepUiWorkflow? = null
    private var currentStepIndex = 0
    private var stepStartedAtMs = 0L
    private var nextAllowedStepAtMs = 0L
    private var backRecoveryCount = 0
    private var lastBackPressedAtMs = 0L
    private var relaunchedOnceAfterBack = false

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
            val root = rootInActiveWindow
            val pkg = root?.packageName?.toString() ?: "unknown"
            val report = AccessibilityNodeMatcher.captureRedactedUiSnapshot(root, pkg)
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Dwyane UI Snapshot", report))
            AssistantRuntimeBus.showSnackbar("已擷取 $pkg 畫面元件結構並複製到剪貼簿！")
            AssistantRuntimeBus.speakIfEnabled("已複製目前畫面元件結構")
        }, delayMs)
    }

    private fun startWorkflow(workflow: MultiStepUiWorkflow) {
        activeWorkflow = workflow
        currentStepIndex = 0
        backRecoveryCount = 0
        lastBackPressedAtMs = 0L
        relaunchedOnceAfterBack = false
        stepStartedAtMs = System.currentTimeMillis()
        val initialDelayMs = if (workflow.steps.firstOrNull()?.action == UiStepAction.CLICK_TOP_RIGHT_HEADER_BUTTON) {
            1_100L
        } else {
            450L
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

        val root = rootInActiveWindow ?: run {
            if (BuildConfig.DEBUG) Log.d(TAG, "tick step=${step.stepId} rootInActiveWindow=null")
            return
        }
        if (root.packageName?.toString() != workflow.targetPackage) {
            if (BuildConfig.DEBUG) {
                Log.d(TAG, "tick step=${step.stepId} rootPkg=${root.packageName} != ${workflow.targetPackage}")
            }
            relaunchTargetIfExitedByBack(workflow, now)
            return
        }

        if (trySkipToReadyNextStep(root, workflow, step, now)) return

        val stepSucceeded = executeStep(root, step)
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "tick step=${step.stepId} action=${step.action} succeeded=$stepSucceeded")
        }
        if (stepSucceeded) {
            advanceToNextStep(workflow, step, now)
            return
        }

        if (tryBackRecovery(workflow, now)) return

        if (now - stepStartedAtMs > step.maxWaitMs) {
            if (step.optional) {
                currentStepIndex++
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
        stepStartedAtMs = now
        nextAllowedStepAtMs = now + completedStep.settleDelayMs
        if (currentStepIndex >= workflow.steps.size) {
            finishWorkflow(succeeded = true, reason = "已完成：${workflow.label}")
        } else {
            val next = workflow.steps[currentStepIndex]
            AssistantRuntimeBus.updateStatusBanner(
                "步驟 ${currentStepIndex + 1}/${workflow.steps.size}：${next.description}"
            )
        }
    }

    private fun trySkipToReadyNextStep(
        root: AccessibilityNodeInfo,
        workflow: MultiStepUiWorkflow,
        currentStep: UiStepRule,
        now: Long
    ): Boolean {
        val isClickStep = currentStep.action == UiStepAction.CLICK_NODE ||
            currentStep.action == UiStepAction.CLICK_OPTIONAL
        if (!isClickStep) return false
        val nextStep = workflow.steps.getOrNull(currentStepIndex + 1) ?: return false

        val nextReady = when {
            nextStep.action == UiStepAction.INPUT_TEXT ->
                AccessibilityNodeMatcher.findStrictEditableNode(root, nextStep) != null
            currentStep.action == UiStepAction.CLICK_OPTIONAL &&
                nextStep.action == UiStepAction.CLICK_NODE ->
                AccessibilityNodeMatcher.findMatchingNode(root, nextStep) != null
            else -> false
        }
        if (!nextReady) return false

        currentStepIndex++
        backRecoveryCount = 0
        stepStartedAtMs = now
        nextAllowedStepAtMs = now + 150L
        AssistantRuntimeBus.updateStatusBanner("已就位，直接執行：${nextStep.description}")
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

    private fun executeStep(root: AccessibilityNodeInfo, step: UiStepRule): Boolean {
        return when (step.action) {
            UiStepAction.CLICK_NODE,
            UiStepAction.CLICK_OPTIONAL -> {
                val target = AccessibilityNodeMatcher.findMatchingNode(root, step)
                    ?: step.textPayload
                        ?.takeIf {
                            step.action == UiStepAction.CLICK_NODE &&
                                System.currentTimeMillis() - stepStartedAtMs >= 2_200L
                        }
                        ?.let { AccessibilityNodeMatcher.findResultNodeByText(root, it) }
                    ?: return false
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
        }
    }

    private fun finishWorkflow(succeeded: Boolean, reason: String) {
        activeWorkflow = null
        currentStepIndex = 0
        backRecoveryCount = 0
        lastBackPressedAtMs = 0L
        relaunchedOnceAfterBack = false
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
        private const val TAG = "DwyaneA11y"

        @Volatile
        private var instance: DwyaneAccessibilityService? = null

        fun requestDelayedUiSnapshot(): Boolean {
            val service = instance ?: return false
            service.scheduleUiSnapshotCapture(5_000L)
            return true
        }
    }
}
