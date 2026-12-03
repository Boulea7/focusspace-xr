# 专注舱 FocusSpace

面向 **PICO Space Pro**（PICO OS 6 / PICO Spatial SDK 6.3.4 Spatial Compose）的
空间专注工具：番茄钟、可混音多轨白噪音，以及主面板上最大的可交互件——原创暖木
**电子木鱼**。完全离线、无账号、无数据收集、不申请 `INTERNET` 权限；默认简体
中文，可一键切换 English；白色液态玻璃界面，原创暖木木鱼造型，不使用任何现有
品牌素材。

- 仓库：<https://github.com/Boulea7/focusspace-xr>（公开）
- 规格基线：[`docs/SPEC.md`](docs/SPEC.md)
- 隐私政策：[`PRIVACY.md`](PRIVACY.md)
- 素材台账：[`ASSET_CREDITS.md`](ASSET_CREDITS.md) · 第三方许可：[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) · 代码许可：[`LICENSE`](LICENSE)（MIT）

## 功能

- **番茄钟**：25/5、50/10 预设与 1–120 分钟自定义专注、1–30 分钟短休、5–60
  分钟长休；每 4 个专注块一次长休（轮次可配 2/4/6）；计时在独立 200 ms 状态
  节拍上运行，暂停 / 后台 / 回前台不丢状态。
- **电子木鱼（W1 主件）**：注视木鱼捏合或手柄扳机 / `K` 敲击；程序合成的三种
  木鱼音色（清亮 / 低沉 / 引磬）、180 ms 回弹、暖金光环与粒子、短触觉、计数与
  2 秒连击；缩放 0.8–1.4（`[` / `]`、A−/A+、滑块、双指缩放）。
- **五轨声景混音**：雨、林鸟、风（CC0 OGG）与白噪、棕噪（固定种子脚本合成
  WAV），五轨独立开关与音量、800 ms 淡入淡出、音频焦点处理，可任意叠加。
- **休息呼吸引导**：复用姊妹项目 Cloudbreath 的纯 Kotlin 呼吸领域核心（快照
  复制，来源 commit 记录在 `breath/BreathTimeline.kt` 头注释与
  `THIRD_PARTY_NOTICES.md`，无构建依赖）；方块 4-4-4-4、4-7-8、共振 5.5 次/分，
  相位切换轻铃受「阶段提示音」与音量控制。
- **第二窗口 W2 专注统计**（id `focus_stats`）：今日分钟 / 番茄 / 连续天数 /
  木鱼数四大数字、近 7 天柱状图、可翻页月历打卡、最近 20 条记录；与 W1 共享
  同一进程 `FocusController` StateFlow。
- **无障碍与合规**：60 dp 注视/捏合热区、相邻控件 ≥16 dp 间距、标准焦点与
  语义、大字号档（1.15×）、降低透明度实底高对比、减少动效、Esc / 手柄 B
  逐层返回；零权限、`allowBackup=false`、统计仅存应用私有目录。

## 截图

当前仓库内的画面为管线脚本渲染的界面示意（`tools/make_poster.py`，原创图形、
无第三方品牌素材），正式上架前由使用者本人在 Space Pro 上截取真机画面替换。
真机截图位（建议 2560×1440，放入 `docs/screenshots/` 并在本节补图）：

- `docs/screenshots/w1-desk.png` — W1 专注舱主面板：计时环、电子木鱼、五轨声景
- `docs/screenshots/w2-stats.png` — W2 专注统计：四大数字、近 7 天柱状图、月历打卡
- `docs/screenshots/breathing.png` — 休息呼吸引导相位环与轻铃
- `docs/screenshots/settings.png` — 设置：语言、字号、透明度、提示音

已生成的商店物料（标题「专注舱」）：

| 宽海报 2560×1440 | 电子木鱼详情图 2560×1440 |
| --- | --- |
| ![FocusSpace 宽海报](store/poster-2560x1440.jpg) | ![电子木鱼详情图](store/detail-1.jpg) |

方海报（1024×1024）与图标见 [`store/`](store/README.md)。

## 环境前置

- JDK：本地验证使用 Temurin **21**（`$HOME/.local/share/mise/installs/java/temurin-21`）；
  Vibe Lab 云端构建固定 **JDK 17**（字节码目标 11，兼容两者）。
- Android SDK：compileSdk / targetSdk **35**、minSdk **32**、build-tools 35+；
  本机 `ANDROID_HOME=$HOME/Library/Android/sdk`。
- PICO Spatial BOM **6.3.4** 与 AndroidX / AGP 8.13.2 / Kotlin 2.1.20 依赖走
  公开仓库 `google()`、`mavenCentral()`、`gradlePluginPortal()` 与火山引擎公开
  仓 `https://artifact.bytedance.com/repository/Volcengine`（见
  `settings.gradle.kts`、`gradle/libs.versions.toml`）。首次在 PICO 设备上
  使用 Spatial SDK 需按 PICO 开发者文档接受 SDK 协议。
- 仅 `arm64-v8a`；`packaging.jniLibs.useLegacyPackaging=false`（16 KB 页对齐）。

## 构建与测试

```sh
# 本地（JDK21）：Debug APK + 全部 JVM 单元测试（104 个，含落盘并发/恢复、
# 呼吸时序、i18n 中英字段 parity、Manifest 零权限门禁、音频再生成字节比对）
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline assembleDebug testDebugUnitTest

# 云端口径（JDK17）
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-17 \
ANDROID_HOME=$HOME/Library/Android/sdk \
  ./gradlew --offline assembleDebug testDebugUnitTest

# Release 未签名 APK（Vibe Lab 云端统一签名；默认不挂签名配置）
./gradlew --offline assembleRelease
# 产物：app/build/outputs/apk/release/app-release-unsigned.apk

# 提交前自检（清单 schema/长度/枚举、占位符、物料尺寸体积、APK zipalign -P 16
# 与原生库 16KB ELF 对齐）
python3 -I tools/vibelab_check.py . \
  --apk app/build/outputs/apk/release/app-release-unsigned.apk

# Spatial 人体工学 / 反模式静态门禁（SP-ERG-002 控件间距等）
node /path/to/pico-space-pro-kit-claude/tools/spatial-lint/cli.mjs \
  /path/to/focusspace-xr --strict
```

`tools/vibelab_check.py` 自带测试：`python3 -I tools/test_vibelab_check.py`
（按仓库内既有方式以 unittest 运行）。

## 安装到 Space Pro（由使用者本人执行）

仓库维护者的自动化流程不对正在使用的头显执行任何 adb 写操作；需要真机体验时，
由使用者本人连接设备后执行：

```sh
adb devices                      # 确认 Space Pro 在线
adb install -r app/build/outputs/apk/debug/app-debug.apk
# 或用 debug 签名的 release 变体：
./gradlew assembleRelease -Pvibelab.localDebugSigning=true
adb install -r app/build/outputs/apk/release/app-release.apk
```

真机验收建议：启动后注视顶部/底部控件出现高亮、捏合可激活；敲木鱼有声音、
回弹、金光与短触觉；开 2–3 条声景并快速连点开关（验证淡入淡出竞态）；
完成一个 25 分钟块（或临时改短自定义时长）观察完成面板、长休呼吸相位铃与
W2 月历打卡；按 Esc / 手柄 B 验证逐层返回。

## 三通道操作与键盘映射

| 操作 | 眼动 / 手柄 | 物理键盘 |
| --- | --- | --- |
| 主操作（开始 / 暂停 / 继续） | 注视底部主 CTA 后捏合 / 扳机 | `Space` / `Enter` |
| 敲击木鱼 | 注视木鱼捏合 / 扳机 | `K`（可连按） |
| 统计窗口 W2 | 顶栏「统计」按钮 | `S` |
| 设置 Subwindow | 顶栏齿轮 | `G` |
| 返回 / 关闭弹层 | 手柄 `B`、系统返回 | `Esc` |
| 木鱼缩放 | 缩放行 A−/A+、滑块、双指手势 | `[` / `]` |
| 滑块微调 | 拖拽 / 射线 | 方向键（Shift 大步进） |

键盘处理器忽略长按重复（`repeatCount != 0`），且在结束确认卡、完成面板、设置
Subwindow、清空统计确认打开时停用根级 `Space/Enter/S/G`，把按键链交给最上层
弹层；`Esc` 始终走 `FocusController.handleBack()` 的 SPEC §5.9 优先级链。

## 离线、权限与数据

- 源码 `AndroidManifest.xml` 不声明任何 `<uses-permission>`；合并清单仅含
  AndroidX 自动生成的 `io.github.boulea7.focusspace.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`
  （签名级内部权限）。详见 [`PRIVACY.md`](PRIVACY.md)。
- 设置仅存 `SharedPreferences("focusspace_settings")`；统计仅存
  `filesDir/focusspace/focus-log.json`（原子 tmp→rename + `.bak` + 损坏隔离，
  单线程 IO 串行落盘）；`allowBackup=false`，卸载即清除，应用内可「清空全部
  统计」。
- 高版本 schema 文件触发只读降级横幅（`store_unknown_version`），不崩溃、不覆盖
  高版本文件。

## 物料再生成

图标与海报管线仅需 Pillow（建议 `.venv`）：

```sh
python3 -m venv .venv && .venv/bin/pip install pillow
PY=.venv/bin/python
$PY -I tools/make_woodfish_source.py   # 原创木鱼 1024 透明源 store/source/
$PY -I tools/make_icon.py --accent '#2E5BFF'
# 默认参数即渲染仓库内提交的「专注舱 / FocusSpace」宽海报、详情图与 1024 方海报
$PY -I tools/make_poster.py
# 换文案或接入真机截图时再传参，例如：
# $PY -I tools/make_poster.py --screenshot docs/screenshots/w1-desk.png \
#   --title "专注舱" --title-en "FocusSpace"
```

`make_poster.py` 默认产出 `store/poster-2560x1440.jpg`、`store/detail-1.jpg`
与 `store/square-poster-1024.jpg`；`make_icon.py` 同时产出 `store/icon-1024.jpg`、
启动器 PNG 与 `app/src/main/res/` 下的 PXRC-R1001 三层图标 / SDF 掩码 /
`drawables_3d.xml`，并校验内接圆不透明红线。

`store/detail-1.jpg` 当前是脚本渲染的 FocusSpace 界面 mock；正式提交 Vibe Lab /
Space Program 前，需由使用者本人在 Space Pro 上截取 2560×1440 真机画面，用
`make_poster.py --screenshot <capture>` 替换并按叙事顺序补充 detail-2..7
（见 [`store/README.md`](store/README.md)）。`vibelab.yaml` 中的 Space Program
参赛前缀、App ID、云端提交与最终表单提交均由使用者本人完成；本仓库不配置
远端、不自动 push。

## 仓库结构

```
app/src/main/kotlin/io/github/boulea7/focusspace/
  core/        领域模型、番茄引擎、统计、JSON 编解码、日志存储与串行仓库、设置
  breath/      从 Cloudbreath 快照复制的纯 Kotlin 呼吸核心（无 Android 依赖）
  audio/       五轨 MediaPlayer 混音器、木鱼合成播放、阶段提示 SoundPool
  state/       FocusController（单一 StateFlow、200 ms 节拍、路由、生命周期落盘）
  ui/          FocusDesk(W1)、StatsWindow(W2)、SettingsSubwindow、各面板与令牌
  tokens/      FocusTokens 唯一视觉令牌与玻璃面修饰符
  platform/    FocusApplication、LaunchActivity（OnBackInvoked）
  spatial/     PICO 触觉 / 空间音频适配
  i18n/        中英双语 FocusStrings 表
app/src/test/  JVM 单元测试（104）
tools/         vibelab_check、make_icon、make_poster、make_woodfish_source、
               gen_audio、gen_woodfish、rename_package 与规则 JSON
store/         提交物料（图标 / 海报 / 详情图 / 源图）
docs/          SPEC.md（实现基线）、VIBELAB_RULES.md（上架规则证据）
```

## 致谢

音频 CC0 作者与来源、Cloudbreath 呼吸内核来源 commit、OFL 字体与 PICO 平台
图标集的许可台账见 [`ASSET_CREDITS.md`](ASSET_CREDITS.md) 与
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。
