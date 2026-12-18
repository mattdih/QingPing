
package com.qingping.guard

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

/**
 * 清屏广告识别服务
 *
 * 优化内容：
 * 1. 扩展广告标记和跳过文字识别
 * 2. 识别关闭、X 等图标描述
 * 3. 优先检查屏幕右上区域
 * 4. 保留广告标记验证和统计功能
 * 5. 增加重复点击保护
 *
 * 注意：无法保证识别自绘、图片或视频按钮。
 */
class AdAccessibilityService : AccessibilityService() {

    private var lastActionKey = ""
    private var lastActionAt = 0L

    private val adMarkers = listOf(
        "广告", "推广", "赞助", "广告加载中",
        "ad ·", "sponsored", "advertisement"
    )

    private val skipLabels = listOf(
        "跳过", "跳过广告", "关闭广告",
        "skip ad", "skip", "关闭", "close",
        "dismiss", "关闭推广"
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
        val allText = StringBuilder()
        val candidates = mutableListOf<AccessibilityNodeInfo>()

        collectNodes(root, allText, candidates, 0)

        val content = allText.toString().lowercase(Locale.ROOT)
        val hasAdMarker = adMarkers.any {
            content.contains(it.lowercase(Locale.ROOT))
        }

        if (!hasAdMarker) return

        val screenRect = Rect()
        root.getBoundsInScreen(screenRect)

        val skipNode = candidates
            .filter { isSafeSkipNode(it) }
            .sortedByDescending { isTopRight(it, screenRect) }
            .firstOrNull() ?: return

        val now = System.currentTimeMillis()
        val actionKey = "$pkg|${skipNode.text}|${skipNode.contentDescription}|${content.take(200)}"

        if (actionKey == lastActionKey && now - lastActionAt < 3000L) return

        lastActionKey = actionKey
        lastActionAt = now

        StatsStore.detected(this, pkg)

        val clickable = findClickableAncestor(skipNode)
        val clicked = clickable?.performAction(
            AccessibilityNodeInfo.ACTION_CLICK
        ) == true

        if (clicked) {
            StatsStore.success(this)
        } else {
            StatsStore.failed(this)
        }
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        text: StringBuilder,
        candidates: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (depth > 18) return

        val label = buildString {
            node.text?.let { append(it).append(' ') }
            node.contentDescription?.let { append(it).append(' ') }
        }

        if (label.isNotBlank()) {
            text.append(label).append(' ')

            val normalized = label.lowercase(Locale.ROOT)

            if (skipLabels.any {
                normalized.contains(it.lowercase(Locale.ROOT))
            }) {
                candidates.add(node)
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, text, candidates, depth + 1)
        }
    }

    private fun isSafeSkipNode(node: AccessibilityNodeInfo): Boolean {
        val label = buildString {
            node.text?.let { append(it).append(' ') }
            node.contentDescription?.let { append(it).append(' ') }
        }.lowercase(Locale.ROOT)

        if (unsafeLabels.any { label.contains(it.lowercase(Locale.ROOT)) }) {
            return false
        }

        return node.isEnabled
    }

    private fun isTopRight(
        node: AccessibilityNodeInfo,
        screen: Rect
    ): Boolean {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)

        if (screen.width() <= 0) return false

        val centerX = bounds.centerX()
        val centerY = bounds.centerY()

        return centerX > screen.left + screen.width() * 0.55f &&
            centerY < screen.top + screen.height() * 0.35f
    }

    private fun findClickableAncestor(
        start: AccessibilityNodeInfo
    ): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = start
        var depth = 0

        while (current != null && depth < 6) {
            if (current.isClickable && current.isEnabled) {
                return current
            }

            current = current.parent
            depth++
        }

        return null
    }

    override fun onInterrupt() = Unit
}
