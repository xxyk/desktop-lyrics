<div align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_launcher_art.png" width="104" alt="桌面歌词应用图标">

# 桌面歌词 / Desktop Lyrics

**精致、实时、适配大屏与车载横屏的 Android 悬浮歌词软件**

Android floating lyrics overlay with Material 3 orange theming, MediaSession playback detection, synchronized lyrics, fluid resizing, and customizable static album-tinted or solid backgrounds.

[下载最新版](https://github.com/xxyk/desktop-lyrics/releases/latest) · [English](./README_EN.md) · [隐私说明](./PRIVACY.md) · [更新记录](./CHANGELOG.md)

[![Latest Release](https://img.shields.io/github/v/release/xxyk/desktop-lyrics?display_name=tag&sort=semver&label=release)](https://github.com/xxyk/desktop-lyrics/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/xxyk/desktop-lyrics/total?label=downloads)](https://github.com/xxyk/desktop-lyrics/releases)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)
</div>

## 这是什么

桌面歌词是一款本地实时同步的 Android 歌词悬浮窗。它直接读取播放器公开的 Android MediaSession；在授予桌面歌词“通知使用权”后，即使关闭音乐软件自身的通知展示，也能持续获取当前歌曲和播放进度。

应用按需直连公共歌词源，不依赖自建服务器。本分支基于原项目定制优化，针对 1280×720（10 寸横屏 / 车机）与常规手机体验做了全面 Material 3 改造与功能增强。

## 核心功能

- **标准 Material 3 橙色主题**：支持**跟随系统 / 白天 / 黑夜**三种主题模式，所有设置页面与弹窗自动适配日夜配色。
- **清晰的标签页布局**：主界面拆分为**歌词设置**与**系统与说明**两个标签页，分别管理悬浮参数与权限、主题、更新检查（目标仓库：`github.com/xxyk/desktop-lyrics`）及使用说明。
- **展开 / 折叠独立配置**：通过标签页明确区分**展开模式**与**折叠模式**，分别独立配置与保存窗口宽高、长宽锁定、背景样式、背景透明度、单色背景颜色、歌词字号、歌词颜色与描边。
- **丰富的静态背景与透明度**：支持**透明 / 浅 / 中 / 浓 / 单色**五种静态背景样式（“浅 / 中 / 浓”仅静态调节封面色彩浓淡，不改变透明度）；非透明模式下支持 **0%–100% 背景透明度**调节（默认 `0%` 不透明，`100%` 全透明），单色模式支持预设与 RGB 无级自定义颜色。
- **大屏指触交互优化（1280×720 10 寸适配）**：移除悬浮窗内切歌/播放控制按键与音量显示，简化并等宽固定歌词源按钮（仅显示平台名称，过窄时直接截断不变形），放大**歌词跳转**、**进度条拖动**、**歌词源切换**以及缩放/旋转/关闭按钮的触控热区；未锁定长宽时可在悬浮窗四边/四角直接拖动调整宽高，也可在设置页使用宽高滑块或点击**复位长宽**。
- **自动隐藏控制按钮**：展开模式右上角（旋转/缩放/关闭）与折叠模式左右两侧（扩展/关闭）按钮均默认自动隐藏，轻触或点击悬浮窗时平滑呼出，数秒无操作后再次淡出；修复短歌词在折叠态下的轻微异常左移滚动。
- **缺歌词友好兜底**：未找到歌词时不再仅显示空白提示，而是显示 **`歌曲 - 艺术家`**（如缺少艺术家则仅显示歌名）。
- **启动默认隐藏监听与优先唤醒**：启动软件后默认开启媒体监听并隐藏悬浮窗，检测到播放时自动显示，无播放或暂停时保持隐藏；同时可在**主界面强制开启**，**通知栏快捷显示/隐藏按钮**与**下拉快捷面板磁贴**触发时拥有高于自动隐藏的优先级。
- **默认歌词源与自动优先级**：自动模式下按 **QQ音乐、网易云音乐、LRCLIB** 优先级检索与选用歌词，也可在设置页指定默认优先使用的歌词源。
- **第三方桌面一键开启（如嘟嘟桌面）**：提供可导出快捷方式入口 `com.xyzxyz.desktoplyrics.StartLyricsShortcutActivity`（支持系统 `CREATE_SHORTCUT` 与桌面固定快捷方式），单次点击即可直接开启桌面歌词。
- **多源歌词与翻译发音**：直连 QQ 音乐、网易云音乐与 LRCLIB，支持逐字歌词、平台官方译文、罗马音发音显示，以及离线 ML Kit 与自定义 Chat Completions API 补充翻译。

## 兼容性

- Android 8.0（API 26）及以上
- 64 位 ARM 设备（`arm64-v8a`）
- 需要 Android System WebView
- 播放器需要提供标准 Android MediaSession

如果悬浮窗被系统省电策略清理，请允许应用自启动，并将电池策略设为“不限制”。

## 安装与使用

1. 前往 [Releases](https://github.com/xxyk/desktop-lyrics/releases/latest) 下载最新版 APK。
2. 安装并打开“桌面歌词”。
3. 在**系统与说明**标签页授予**通知使用权**和**悬浮窗权限**（Android 13+ 建议同时授予通知栏控制权限）。
4. 返回**歌词设置**标签页点击**开启歌词悬浮窗**，播放音乐即可同步显示。
5. 点击缩放按钮切换展开/折叠；双击进入全屏；展开模式右上角与折叠模式两侧的控制按钮默认隐藏，轻触悬浮窗即可显示；未锁定长宽时可直接在窗口四边/四角拖动调整宽高，展开模式下支持旋转 90°。
6. 拖动底部进度条或点击任意带时间轴的歌词可跳转播放进度；单击歌词源按钮切换来源（固定宽度展示平台名，不再滚动），双击重匹配并记忆，长按恢复自动。

## 权限与隐私

| 权限 | 用途 |
| --- | --- |
| 通知使用权 | 仅用于访问其他播放器公开的 MediaSession，不读取通知正文 |
| 悬浮窗 | 在其他应用上方显示实时歌词 |
| 通知权限（Android 13+） | 显示前台保活通知及快速显示/隐藏歌词按钮 |
| 网络访问 | 向公共歌词/音乐平台搜索歌词和备用封面，并低频率检查 GitHub 新版本 |
| 前台服务 | 保持用户主动开启的悬浮窗持续运行 |

应用不申请定位权限，不读取麦克风，不上传位置或完整播放历史。详细内容见 [PRIVACY.md](./PRIVACY.md)。

## 第三方桌面快捷方式集成

- **通用方式（嘟嘟桌面 / 车机桌面等）**：在桌面添加“快捷方式 / 系统小组件”，选择 **“开启桌面歌词”**（由 `StartLyricsShortcutActivity` 响应 `android.intent.action.CREATE_SHORTCUT`）。
- **直接启动 Component**：`com.xyzxyz.desktoplyrics/.StartLyricsShortcutActivity`（Action：`com.xyzxyz.desktoplyrics.action.SHORTCUT_OPEN_LYRICS`）。

## 从源码构建

使用 Android Studio 打开仓库，或在已配置 Android SDK（compileSdk 34）与 JDK 17 的环境中运行：

```bash
./gradlew assembleRelease
```

如需生成签名 APK，将 `keystore.properties.example` 复制为 `keystore.properties`，填写签名信息后构建（真实密钥与密码已被 `.gitignore` 排除）。

## 项目信息

- 当前版本：`1.02`（versionCode `102`）
- Android 包名：`com.xyzxyz.desktoplyrics`
- 仓库地址：<https://github.com/xxyk/desktop-lyrics>
