# 电视直播 TVLive

一个面向 **Android TV / Google TV** 的轻量级电视直播 App，可在 **TCL 电视** 上安装使用。
内置公开直播源，支持在线更新与自定义 m3u 源，遥控器操作，大屏自适应。

## 功能特性
- 左侧频道列表 + 右侧播放画面，遥控器 **上/下** 移动、**确认键** 切换频道
- 内置默认公开直播源（月光直播），首次打开自动加载并播放
- 设置页可一键切换预设源，或填入你自己的 m3u / m3u8 地址
- 内置可用测试流作为兜底，网络或源失效时也不会白屏
- 基于 Media3 ExoPlayer，原生支持 HLS(m3u8) 直播流

## 关于“内置直播源”
直播源是**互联网公开资源**，稳定性随网络与提供方变化，可能随时失效，并非“永久最新”。
本 App 采用「默认源 + 可随时换源」的设计：
- 默认源 `https://live.fanmingming.com/tv.m3u`（聚合 CCTV / 省级卫视等）
- 设置中还提供 `IPTV-org CN` 预设，也可粘贴任何公开 m3u 地址
- 频道列表实时从源拉取，天然保持“最新”

> 本软件仅作播放器与聚合展示，请遵守当地法律法规，仅用于个人观看。

## 如何获取安装包（APK）
本机环境无法直连编译 Android APK，提供两种获取方式：

### 方式一：GitHub Actions 云端编译（推荐，无需安装任何软件）
1. 在 GitHub 新建一个**空仓库**（不要勾选 README / .gitignore）。
2. 双击本目录的 `push-to-github.bat`，粘贴仓库地址 `https://github.com/用户名/仓库名.git` 回车；按提示登录 GitHub（或用 PAT 作密码）即可完成推送。
   - 也可手动执行：
     ```bash
     git remote add origin https://github.com/用户名/仓库名.git
     git push -u origin master
     ```
3. **推送后 Actions 会自动触发编译**，无需手动点 Run。进仓库 → **Actions → Build TVLive APK**，等约 3–6 分钟，在 **Artifacts** 中下载 `TVLive-debug-apk`（内含 `app-debug.apk`）。

### 方式二：Android Studio 本地编译
1. 安装 [Android Studio](https://developer.android.com/studio)（自带 SDK）。
2. 打开本目录（File → Open）。
3. 菜单 **Build → Build Bundle(s) / APK(s) → Build APK(s)**。
4. 在 `app/build/outputs/apk/debug/` 取得 `app-debug.apk`。

## 安装到 TCL 电视
电视需开启「未知来源」安装：
**设置 → 安全和限制 → 未知来源应用 → 允许**。

然后任选一种方式：
- **U 盘**：把 `app-debug.apk` 拷到 U 盘，插到电视，用「文件管理器 / 高清播放器」找到 apk 安装。
- **ADB（电脑与电视同一 WiFi）**：
  ```bash
  adb connect 电视IP:5555
  adb install app-debug.apk
  ```
  电视上需开启「开发者模式 → USB 调试 / 网络调试」（连按版本号 7 次开启开发者模式）。

## 使用说明
- 打开 App，左侧为频道列表，右侧为播放画面。
- 遥控器：**上 / 下** 移动选择，**确认键** 切换频道。
- 按 **菜单键（MENU）** 打开「直播源设置」，可更换 / 自定义源；返回主界面会自动重载。

## 目录结构
```
安卓TV直播/
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/tvlive/
│       │   ├── model/Channel.kt
│       │   ├── data/M3UParser.kt
│       │   ├── data/SourceRepository.kt
│       │   └── ui/  (MainActivity / SettingsActivity / ChannelAdapter)
│       └── res/  (layout / values / drawable / raw)
├── build.gradle
├── settings.gradle
├── gradle.properties
├── .github/workflows/build.yml   # 云端编译 APK
└── README.md
```

## 自定义默认源（可选）
想让 App 一打开就用你信任的源，可在 `app/src/main/java/com/example/tvlive/data/SourceRepository.kt`
中修改 `DEFAULT_SOURCE` 常量，或在 App 内设置页直接粘贴地址，无需改代码。
