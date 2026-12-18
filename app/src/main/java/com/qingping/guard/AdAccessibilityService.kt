
package com.qingping.guard

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

class AdAccessibilityService : AccessibilityService() {

    private var lastActionKey = ""
    private var lastActionAt = 0L

    private val skipLabels = listOf(
        "跳过广告", "跳过", "skip ad", "skip"
    )

    private val unsafeLabels = listOf(
        "退出", "返回", "取消", "确认",
        "立即下载", "立即打开", "安装"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !StatsStore.isEnabled(this)) return

        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "android") return

        val root = rootInActiveWindow ?: return
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, candidates, 0)

        val screen = Rect()
        root.getBoundsInScreen(screen)

        val skipNode = candidates
            .filter { isSafeSkipNode(it) }
            .filter { findClickableAncestor(it) != null }
            .sortedByDescending { isTopRight(it, screen) }
            .firstOrNull() ?: return

        val clickable = findClickableAncestor(skipNode) ?: return

        val now = System.currentTimeMillis()
        val actionKey = "$pkg|${getLabel(skipNode)}"

        if (actionKey == lastActionKey && now - lastActionAt < 3000L) return

        lastActionKey = actionKey
        lastActionAt = now

        StatsStore.detected(this, pkg)

        val clicked = clickable.performAction(
            AccessibilityNodeInfo.ACTION_CLICK
        )

        if (clicked) {
            StatsStore.success(this)
        } else {
            StatsStore.failed(this)
        }
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        result: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (depth > 18) return

        val label = getLabel(node).lowercase(Locale.ROOT)

        if (skipLabels.any { label.contains(it) }) {
            result.add(node)
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, result, depth + 1)
        }
    }

    private fun getLabel(node: AccessibilityNodeInfo): String {
        return buildString {
            node.text?.let { append(it).append(' ') }
            node.contentDescription?.let { append(it).append(' ') }
        }.trim()
    }

    private fun isSafeSkipNode(node: AccessibilityNodeInfo): Boolean {
        val label = getLabel(node).lowercase(Locale.ROOT)

        if (!node.isEnabled || label.isBlank()) return false

        if (unsafeLabels.any { label.contains(it) }) return false

        return true
    }

    private fun isTopRight(node: AccessibilityNodeInfo, screen: Rect): Boolean {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)

        if (screen.width() <= 0 || screen.height() <= 0) return false

        return bounds.centerX() > screen.left + screen.width() * 0.55f &&
            bounds.centerY() < screen.top + screen.height() * 0.40f
    }

    private fun findClickableAncestor(
        start: AccessibilityNodeInfo
    ): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = start
        var depth = 0

        while (current != null && depth < 6) {
            if (current.isClickable && current.isEnabled) return current
            current = current.parent
            depth++
        }

        return null
    }

    override fun onInterrupt() = Unit
}
