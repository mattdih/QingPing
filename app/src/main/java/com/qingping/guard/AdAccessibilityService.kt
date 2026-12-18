package com.qingping.guard

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

/**
 * MVP 规则引擎：
 * 1. 页面中必须出现广告语义标记；
 * 2. 同一页面必须出现明确的“跳过”控件；
 * 3. 仅尝试点击该控件，不对普通页面自动执行 BACK。
 *
 * 自定义绘制、图片/视频广告及受保护窗口可能无法读取。
 */
class AdAccessibilityService : AccessibilityService() {
    private var lastActionKey = ""
    private var lastActionAt = 0L

    private val adMarkers = listOf(
        "广告", "推广", "赞助", "广告加载中", "ad ·", "sponsored", "advertisement"
    )
    private val skipLabels = listOf(
        "跳过", "跳过广告", "关闭广告", "skip ad", "skip"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !StatsStore.isEnabled(this)) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "android") return

        val root = rootInActiveWindow ?: return
        val allText = StringBuilder()
        val skipNodes = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, allText, skipNodes, 0)

        val content = allText.toString().lowercase(Locale.ROOT)
        val hasAdMarker = adMarkers.any { content.contains(it.lowercase(Locale.ROOT)) }
        if (!hasAdMarker) return

        val skipNode = skipNodes.firstOrNull() ?: return
        val now = System.currentTimeMillis()
        val actionKey = "$pkg|${content.take(240)}"
        if (actionKey == lastActionKey && now - lastActionAt < 2500L) return
        lastActionKey = actionKey
        lastActionAt = now

        StatsStore.detected(this, pkg)

        // 仅对明确的跳过文字执行点击；若节点不可点击，向上查找可点击父节点。
        val clickable = findClickableAncestor(skipNode)
        val clicked = clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        if (clicked) StatsStore.success(this) else StatsStore.failed(this)
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        text: StringBuilder,
        skipNodes: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (depth > 18) return

        val label = buildString {
            node.text?.let { append(it).append(' ') }
            node.contentDescription?.let { append(it).append(' ') }
        }
        if (label.isNotBlank()) {
            text.append(label)
            val normalized = label.lowercase(Locale.ROOT)
            if (skipLabels.any { normalized.contains(it.lowercase(Locale.ROOT)) }) {
                skipNodes.add(node)
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, text, skipNodes, depth + 1)
        }
    }

    private fun findClickableAncestor(start: AccessibilityNodeInfo): AccessibilityNodeInfo? {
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
