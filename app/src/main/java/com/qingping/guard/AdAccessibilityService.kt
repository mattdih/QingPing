
package com.qingping.guard

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AdAccessibilityService : AccessibilityService() {

    private var lastActionKey = ""
    private var lastActionAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !StatsStore.isEnabled(this)) return

        StatsStore.event(this)

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "android") return

        val root = rootInActiveWindow ?: return

        val candidates = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, candidates, 0)

        if (candidates.isNotEmpty()) {
            StatsStore.skipText(this)
        }

        val candidate = candidates.firstOrNull() ?: return

        val bounds = Rect()
        candidate.getBoundsInScreen(bounds)
        if (bounds.isEmpty) return

        val now = System.currentTimeMillis()
        val actionKey = "$pkg|$bounds"

        // 同一个位置1秒内只尝试点击一次。
        if (actionKey == lastActionKey && now - lastActionAt < 1000L) {
            return
        }

        lastActionKey = actionKey
        lastActionAt = now

        clickAt(bounds.exactCenterX(), bounds.exactCenterY())
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        result: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (depth > 25) return

        val text = node.text?.toString().orEmpty()
        val description = node.contentDescription?.toString().orEmpty()
        val label = text + description

        if (label.contains("跳过", ignoreCase = true)) {
            result.add(node)
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, result, depth + 1)
        }
    }

    private fun clickAt(x: Float, y: Float) {
        val path = Path().apply {
            moveTo(x, y)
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

    override fun onInterrupt() = Unit
}
