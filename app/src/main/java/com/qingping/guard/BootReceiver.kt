package com.qingping.guard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 只记录设备启动事件。
 * 不尝试从后台强行启动无障碍服务；该服务必须由用户在系统设置中启用，
 * 是否在重启后保持启用由 Android 版本和设备厂商决定。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            StatsStore.boot(context)
        }
    }
}
