# 清屏（QingPing）Android MVP

一个原生 Kotlin Android 项目，目标是提供本地广告页面辅助识别、跳过控件点击尝试和基础统计。

## 项目参数

- applicationId：`com.qingping.guard`
- 最低 Android：8.0（API 26）
- compileSdk / targetSdk：35
- Kotlin：2.0.21
- Android Gradle Plugin：8.7.3
- JDK：17
- 无第三方运行时依赖

## 用 Android Studio 编译

1. 安装较新的 Android Studio。
2. 安装 Android SDK Platform 35 和 Android SDK Build-Tools。
3. 安装 JDK 17（Android Studio 自带的 JBR 17 通常可用）。
4. 解压项目，Android Studio 选择 `Open`，打开 `QingPing` 文件夹。
5. 等待 Gradle Sync 完成。
6. 连接 Android 手机，打开开发者选项和 USB 调试。
7. 点击 Run，或使用 Build > Build Bundle(s) / APK(s) > Build APK(s)。

生成的 APK 通常位于：

`app/build/outputs/apk/debug/app-debug.apk`

也可以在项目根目录执行：

```bash
gradle assembleDebug
```

如果本机没有 Gradle 命令，直接使用 Android Studio 的 Gradle 面板即可。首次同步需要联网下载 Gradle 和 Android Gradle Plugin。

## 手机上启用

1. 安装 APK 并打开“清屏”。
2. 点击“开启 / 管理无障碍服务”。
3. 在系统无障碍设置中找到“清屏广告识别服务”，由用户手动开启。
4. 返回清屏，确认规则开关开启。
5. 用普通测试应用验证，并观察统计变化。

不同厂商系统的设置名称可能不同。

## 当前实现

- 监听窗口状态变化和窗口内容变化。
- 在可访问节点中搜索广告语义标记。
- 同一页面还必须存在明确的“跳过”文字，才尝试点击对应控件。
- 对无法点击的节点，最多向上查找 6 层可点击父节点。
- 记录疑似广告检测次数、点击成功次数和点击失败次数。
- 本地 SharedPreferences 统计，不上传数据。
- 接收开机广播并记录启动时间；不会从后台强行启动无障碍服务。

## 明确限制

- 这不是 VPN、DNS 或系统级网络过滤器。
- 无法可靠阻止任意第三方应用发起的网页、应用商店或深层链接跳转。
- 无法保证识别图片广告、视频广告、自定义绘制界面、受保护窗口或无障碍节点不可见的内容。
- “点击成功”只表示 Android 接受了无障碍点击动作，不代表广告一定已关闭。
- Android 和厂商电池管理可能停止或限制后台组件；普通应用无法保证永久驻留。
- 开机广播只记录启动事件，不能代替用户重新检查无障碍服务状态。
- 目前没有悬浮窗遮挡、OCR、逐应用白名单/黑名单、云端规则和每日趋势图。

## 隐私

本版本不申请联网权限，不上传界面内容或统计数据。无障碍服务会读取其他应用中系统允许访问的可访问性节点，仅用于本地规则判断。用户必须在系统设置中明确启用该服务。

## 下一阶段建议

- 增加逐应用启用/排除列表。
- 增加规则命中详情和“撤销/误拦截反馈”。
- 加入每日统计图表。
- 在充分评估误触风险后，再研究 OCR 图片广告识别。
- 如需上架应用商店，先核对目标商店关于无障碍 API、数据披露和权限使用的最新政策。
