
package com.qingping.guard

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

class AdAccessibilityService : AccessibilityService() {

    private var lastScanAt = 0L
    private var lastScanPackage = ""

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

        // 记录服务收到的事件。
        StatsStore.event(this)

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "android") return

        val now = System.currentTimeMillis()

        if (pkg != lastScanPackage || now - lastScanAt >= 1500L) {
            lastScanPackage = pkg
            lastScanAt = now
            StatsStore.detected(this, pkg)
        }

        val root = rootInActiveWindow ?: return
        val candidates = mutableListOf<AccessibilityNodeInfo>()

        collectNodes(root, candidates, 0)

        // 找到跳过文字。
        if (candidates.isNotEmpty()) {
            StatsStore.skipText(this)
        }

        val screen = Rect()
        root.getBoundsInScreen(screen)

        val candidate = candidates
            .filter { isSafeSkipNode(it) }
            .filter { isTopRight(it, screen) }
            .maxByOrNull { getLabel(it).length } ?: return

        val bounds = Rect()
        candidate.getBoundsInScreen(bounds)
        if (bounds.isEmpty) return

        val actionKey = "$pkg|${getLabel(candidate)}|$bounds"
        if (actionKey == lastActionKey && now - lastActionAt < 3000L) return

        lastActionKey = actionKey
        lastActionAt = now

        val clickable = findClickableAncestor(candidate)

        if (clickable != null) {
            StatsStore.clickable(this)

            if (clickable.performAction(
                    AccessibilityNodeInfo.ACTION_CLICK
                )
            ) {
                StatsStore.success(this)
                return
            }
        }

        // 控件点击失败时，尝试点击文字所在位置。
        val path = Path().apply {
            moveTo(bounds.exactCenterX(), bounds.exactCenterY())
        }

        val gesture = GestureDescription.Builder()
            .addStroke(
                GestureDescription.StrokeDescription(path, 0, 80)
            )
            .build()

        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(
                    gestureDescription: GestureDescription?
                ) {
                    StatsStore.gesture(this@AdAccessibilityService)
                    StatsStore.success(this@AdAccessibilityService)
                }

                override fun onCancelled(
                    gestureDescription: GestureDescription?
                ) {
                    StatsStore.failed(this@AdAccessibilityService)
                }
            },
            null
        )

        if (!dispatched) {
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

    private fun isTopRight(
        node: AccessibilityNodeInfo,
        screen: Rect
    ): Boolean {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)

        if (screen.width() <= 0 || screen.height() <= 0) return false
        if (bounds.isEmpty) return false

        return bounds.centerX() > screen.left + screen.width() * 0.55f &&
            bounds.centerY() < screen.top + screen.height() * 0.40f &&
            bounds.width() < screen.width() * 0.35f &&
            bounds.height() < screen.height() * 0.18f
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
