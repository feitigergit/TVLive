# 秀创电视直播（Xiuchuang TV Live）

面向 **Android TV / Google TV / TCL 电视** 的轻量级电视直播播放器，基于 Kotlin + Media3 ExoPlayer。

## 功能特性
- **二级菜单选台**：一级菜单按清晰度分为 `8K 超高清 / 4K 超高清 / 1K 全高清 / 720P 高清 / 标清及其他 / 全部频道`，每个大类显示频道数量；进入大类后的二级菜单才是具体播放源（未标注清晰度的流默认归入 1K 全高清）
- **自动全屏**：播放成功后约 2.5 秒自动收起侧栏与顶部栏，视频全屏显示；菜单无操作 9 秒也会自动收起
- **手动全屏 / 呼出菜单**：顶部「隐藏频道 / 频道」「全屏」按钮可切换；遥控器 **菜单键 / 信息键** 切换侧栏，**返回键**在全屏时呼出菜单、在二级菜单返回一级分类、在一级菜单再次按下退出
- 遥控器 **上/下** 选择、**确认键**进入分类或播放；鼠标点击视频画面也可切换菜单显隐
- **多源自动轮换**：默认依次尝试 4 个经实测可达的公开 m3u 源，任一成功即加载
- **自动跳台**：当前频道失效 / 超时 12 秒时自动尝试下一条线路（最多 12 次），不白屏
- **内置实测兜底**：应用内附带 34 个已验活央视/卫视频道 + 2 条测试流，断网或全部在线源失败时仍可打开界面
- **崩溃可视化**：意外异常会记录 `crash.log` 并在下次启动时显示堆栈，便于定位问题
- 设置页可一键切换预设源或粘贴任意 m3u 地址（自定义源优先）

## 内置直播源（2026-12-27 实测可达）
| 预设 | 地址 |
|---|---|
| 晴熊实测源（央视/卫视，每小时更新） | `https://raw.githubusercontent.com/Qingyxiong/live-sources/main/live.m3u` |
| DailyIPTV 验活源（每日更新） | `https://raw.githubusercontent.com/mymsnn/DailyIPTV/main/outputs/full_validated.m3u` |
| jsDelivr 国内镜像 | `https://cdn.jsdelivr.net/gh/Qingyxiong/live-sources@main/live.m3u` |
| IPTV-org CN | `https://iptv-org.github.io/iptv/countries/cn.m3u` |

> 公开直播源属于互联网共享资源，时效性与地区限制无法保证；App 仅作播放器与聚合展示，请仅用于个人观看并遵守当地法律法规。

## 获取 APK
### 方式一：GitHub Actions 云端编译（推荐）
推送后 Actions 自动触发：仓库 → **Actions → Build 秀创电视直播 APK** → **Artifacts** 下载 `XiuchuangTVLive-debug-apk`（内含 `app-debug.apk`）。

也可双击 `push-to-github.bat` 输入 `https://github.com/用户名/仓库名.git`，浏览器授权登录即可推送。

### 方式二：Android Studio 本地编译
打开本目录 → **Build → Build APK(s)** → 取 `app/build/outputs/apk/debug/app-debug.apk`。

## 安装到 TCL 电视
电视开启 **设置 → 安全和限制 → 未知来源应用 → 允许**，然后：
- **U 盘**：拷入 `app-debug.apk`，插电视用文件管理器安装
- **ADB**：`adb connect 电视IP:5555` → `adb install app-debug.apk`

## 在电脑应用宝中测试
应用宝电脑版（Androws，Android 12）可直接打开本地 APK 安装。若电脑需要 HTTP 代理才能上网，模拟器内可能无法直连直播源，此时 App 会显示「内置兜底」频道或提示换源；这是模拟器网络环境限制，不影响电视联网播放。

## 目录结构
```
├── app/src/main/java/com/example/tvlive/
│   ├── TVLiveApp.kt                  # 全局异常记录
│   ├── model/Channel.kt
│   ├── model/QualityCategory.kt       # 清晰度一级分类规则
│   ├── data/M3UParser.kt             # m3u 解析与过滤
│   ├── data/SourceRepository.kt      # 多源自动切换
│   └── ui/ (MainActivity / SettingsActivity / ChannelAdapter)
├── app/src/main/res/raw/default_source.m3u   # 实测兜底频道
├── .github/workflows/build.yml       # 云端编译
└── README.md
```
