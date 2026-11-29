package com.dwyanelin.dwyanebot.service

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class DwyaneAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        val task = AssistantRuntimeBus.consumeUiAutomationIfValid(pkg) ?: return
        val root = rootInActiveWindow ?: return

        val textToInject = task.searchQuery ?: task.inputText ?: return
        val editableNode = findEditableOrSearchNode(root)
        if (editableNode != null) {
            editableNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            editableNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    textToInject
                )
            }
            editableNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }
    }

    override fun onInterrupt() = Unit

    private fun findEditableOrSearchNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable) return node

        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        val text = node.text?.toString()?.lowercase().orEmpty()
        val viewId = node.viewIdResourceName?.lowercase().orEmpty()
        val looksLikeSearchTrigger = desc.contains("搜尋") || desc.contains("search") ||
            text.contains("搜尋") || viewId.contains("search")

        if (looksLikeSearchTrigger && node.isClickable) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }

        for (i in 0 until node.childCount) {
            val found = findEditableOrSearchNode(node.getChild(i))
            if (found != null) return found
        }
        return null
    }
}
