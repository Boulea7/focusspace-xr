# 专注舱 FocusSpace

面向 **PICO Space Pro**（PICO OS 6 / PICO Spatial SDK 6.3.4 Spatial Compose）的
空间专注工具：番茄钟、可混音多轨白噪音，以及主面板上最大的可交互件——原创暖木
**电子木鱼**。完全离线、无账号、无数据收集、不申请 `INTERNET` 权限；默认简体
中文，可一键切换 English；白色液态玻璃界面，原创暖木木鱼造型，不使用任何现有
品牌素材。

- 仓库：<https://github.com/Boulea7/focusspace-xr>（公开）
- 规格基线：[`docs/SPEC.md`](docs/SPEC.md)
- 路演工具包：[`docs/ROADSHOW.md`](docs/ROADSHOW.md)（3 分钟故事板、头显演示 Runbook、官方评分映射与 8 个评委问答）
- 30 分钟稳定性 Soak 清单：[`docs/SOAK_CHECKLIST.md`](docs/SOAK_CHECKLIST.md)（真机协议、风险→代码位置表、45 模拟分钟确定性仿真结果）
- 隐私政策：[`PRIVACY.md`](PRIVACY.md)
- 素材台账：[`ASSET_CREDITS.md`](ASSET_CREDITS.md) · 第三方许可：[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) · 代码许可：[`LICENSE`](LICENSE)（MIT）

## 功能

- **番茄钟**：25/5、50/10 预设与 1–120 分钟自定义专注、1–30 分钟短休、5–60
  分钟长休；每 4 个专注块一次长休（轮次可配 2/4/6）；计时在独立 200 ms 状态
  节拍上运行，暂停 / 后台 / 回前台不丢状态。
- **电子木鱼（W1 主件）**：注视木鱼捏合或手柄扳机 / `K` 敲击；程序合成的三种
  木鱼音色（清亮 / 低沉 / 引磬），`T` 键按 清亮→低沉→引磬 循环切换（切换时试敲
  一声）、180 ms 回弹、暖金光环与粒子、短触觉、计数与
  2 秒连击；缩放 0.8–1.4（`[` / `]`、A−/A+、滑块、双指缩放）；木鱼音效可在
  木鱼卡片或设置中独立开关（默认开启、持久化，静音不影响计数 / 连击 / 触觉）。
- **五轨声景混音**：雨、林鸟、风（CC0 OGG）与白噪、棕噪（固定种子脚本合成
  WAV），五轨独立开关与音量、800 ms 淡入淡出、音频焦点处理，可任意叠加。
- **休息呼吸引导**：复用姊妹项目 Cloudbreath 的纯 Kotlin 呼吸领域核心（快照
  复制，来源 commit 记录在 `breath/BreathTimeline.kt` 头注释与
  `THIRD_PARTY_NOTICES.md`，无构建依赖）；方块 4-4-4-4、4-7-8、共振 5.5 次/分，
  相位切换轻铃受「阶段提示音」与音量控制。
- **第二窗口 W2 专注统计**（id `focus_stats`）：今日分钟 / 番茄 / 连续天数 /
  木鱼数四大数字、近 7 天柱状图、可翻页月历打卡、最近 20 条记录、
  **成就徽章墙（12 枚里程碑，纯本地日志派生：番茄 / 连续天数 / 木鱼累计 /
  连击，金色已解锁与灰阶进度确定性评估，Canvas 自绘徽章无图片资源）**；零记录
  新用户首屏为居中空状态英雄卡（标题「还没有专注记录」+ 引导文案 + 全宽
  「去开始第一个专注」CTA，点击关闭统计窗回到 W1）；提前结束的未完成专注按
  真实秒数记录与展示（如「0 分 12 秒 · 专注」），自然完成与休息行仍显示计划
  分钟；与 W1 共享
  同一进程 `FocusController` StateFlow。设置「数据」区提供「载入演示数据」：
  一键播种与商店同款的确定性近 28 天记录（今日 128 分钟 · 6 番茄 · 28 天 ·
  36 木鱼击，含确认卡与返回键层级），仅用于体验，可随时用「清空全部统计」删除。
- **无障碍与合规**：60 dp 注视/捏合热区、相邻控件 ≥16 dp 间距、标准焦点与
  语义、大字号档（1.15×）、降低透明度实底高对比、减少动效、Esc / 手柄 B
  逐层返回；零权限、`allowBackup=false`、统计仅存应用私有目录。

## 截图

`store/screens/` 内 20 张 `real-*.png` 是**应用自身 Compose UI 在 JVM 上的真实渲染帧**
（Roborazzi 1.49.0 + Robolectric 4.18.1 NATIVE Skia，由 `:app:recordStoreScreens`
生成；逐帧状态与生成方式见 [`store/README.md`](store/README.md)），覆盖 W1 首屏
双栏同框与 880×600 窄栏回退、运行中英、木鱼特写 / 音效开关 / 音色缩放控件、
**5 步首启引导（real-coach-step-1..5-zh）**、休息
呼吸、五轨混音、W2 统计顶部 KPI/7 日图、**零记录空状态英雄卡（real-stats-empty-zh）**、
12 月历锚点帧与 12 枚成就徽章墙，以及
设置内「载入演示数据」确认卡。它们是 Compose JVM
渲染帧，**不是 PICO Space Pro 头显真机截图**。

| W1 首屏双栏 · 生产默认 1120×720（2240×1440） | W1 窄断点回退 · 880×600（1760×1200） |
| --- | --- |
| ![W1 首屏双栏：计时环与木鱼同框](store/screens/real-desk-overview-zh.png) | ![W1 880×600 单栏回退](store/screens/real-desk-narrow-zh.png) |
| [`real-desk-overview-zh.png`](store/screens/real-desk-overview-zh.png)：无锚点、scroll=0 的生产几何；玻璃内宽 1048dp ≥ 900dp 断点走双栏——左栏完整 240dp 计时环（20:48 / 专注中 / 第 1/4 轮 + 蓝色弧）与番茄配置，右栏 216dp 紧凑木鱼英雄（今日 36 击、连击 x5、完整木鱼、提示与「木鱼音效」开关，以及紧凑单行三音色与 A−/百分比/A+/滑块缩放行；卡片超高部分由右栏滚动与 40dp 渐隐兜底，完整控件见下方 fish-controls 锚定帧），底部暂停 / 结束栏常驻 | [`real-desk-narrow-zh.png`](store/screens/real-desk-narrow-zh.png)：880×600 窗口下限（玻璃内宽 808dp < 900dp）保留原单栏顺序，TIMER_CARD 锚定 286dp 大环卡，锁定窄断点不回归 |

| W1 运行中 · 中文（2240×1440） | W1 Running · English（2240×1440） |
| --- | --- |
| ![W1 专注舱运行中中文](store/screens/real-desk-running-zh.png) | ![W1 running English](store/screens/real-desk-running-en.png) |
| [`real-desk-running-zh.png`](store/screens/real-desk-running-zh.png)：25/5 专注 RUNNING、蓝色进度环、第 1/4 轮、木鱼今日 36 击与连击 x5 的双栏锚定帧 | [`real-desk-running-en.png`](store/screens/real-desk-running-en.png)：同一帧状态的完整英文 locale（Focusing / Round 1 / 4 / 36 taps today / Combo x5 / Wooden fish sound），栏序与尺寸和中文一致 |

| 木鱼特写（2240×1440） | 木鱼音色 / 缩放控件（2240×1440） |
| --- | --- |
| ![原创暖木电子木鱼特写](store/screens/real-desk-fish-strike-zh.png) | ![木鱼三种音色与缩放行](store/screens/real-desk-fish-controls-zh.png) |
| [`real-desk-fish-strike-zh.png`](store/screens/real-desk-fish-strike-zh.png)：WoodfishPad 卡片 340dp 英雄特写，今日 36 击 + 增强连击 x5 徽章、注视提示、木鱼音效开关与三音色 / A− A+ 缩放行 | [`real-desk-fish-controls-zh.png`](store/screens/real-desk-fish-controls-zh.png)：宽右栏 FISH_CONTROLS 锚定的真实紧凑控件帧，清亮 / 低沉 / 引磬轻叮单行分段与 A−/100%/A+ 缩放行（百分比为紧凑字号），与生产默认宽栏木鱼卡内的控件块一致，下方接五轨声景卡 |

| 木鱼音效开关证据（1280×1560） |
| --- |
| ![木鱼音效开关开启态](store/screens/real-desk-fish-sound-zh.png) |
| [`real-desk-fish-sound-zh.png`](store/screens/real-desk-fish-sound-zh.png)：木鱼卡提示语下方「木鱼音效」行与开启态 Switch（独立持久化静音入口，设置 → 电子木鱼内有同一开关） |

| 首启 5 步引导 · 第 1 步（2240×1440） | 首启 5 步引导 · 第 5 步末步即开始（2240×1440） |
| --- | --- |
| ![首启引导第 1 步：欢迎使用专注舱](store/screens/real-coach-step-1-zh.png) | ![首启引导第 5 步：到点自动记录，主按钮为开始专注](store/screens/real-coach-step-5-zh.png) |
| [`real-coach-step-1-zh.png`](store/screens/real-coach-step-1-zh.png)：固定在顶栏下方、滚动区之外的分页卡，`1 / 5` 指示与圆点、报告 §5 逐字文案、上一步 / 跳过引导 / 下一步；背景 READY 计时环已显示将开始的 `25:00` | [`real-coach-step-5-zh.png`](store/screens/real-coach-step-5-zh.png)：`5 / 5` 末页主按钮复用「开始专注」，点击写入 `coach_tour_seen_v2` 并直接启动第一个专注；第 2–4 帧为 `real-coach-step-2..4-zh.png`，设置 → 关于内可「重新查看首次引导」 |

| 休息呼吸引导（2240×1440） | 五轨声景混音（2192×1320） |
| --- | --- |
| ![休息呼吸方块模式相位环](store/screens/real-break-breath-zh.png) | ![五轨可混音声景面板](store/screens/real-soundscape-mix-zh.png) |
| [`real-break-breath-zh.png`](store/screens/real-break-breath-zh.png)：完成 25 分钟专注后的 5 分钟短休、方块 4-4-4-4 相位环（吸气 2 / 04:58）与引导开关、4-7-8 / 方块 / 共振分段 | [`real-soundscape-mix-zh.png`](store/screens/real-soundscape-mix-zh.png)：雨 40%、林鸟 50% 开启，五轨独立开关与音量 |

| W2 统计顶部 · 四大数字与近 7 日图（1440×1640） | W2 统计 · 12 月历打卡（1440×1640） |
| --- | --- |
| ![W2 统计窗口顶部四大数字与七柱图](store/screens/real-stats-top-zh.png) | ![W2 统计窗口 2026 年 12 月历锚点帧](store/screens/real-stats-week-zh.png) |
| [`real-stats-top-zh.png`](store/screens/real-stats-top-zh.png)：scroll=0 首帧——今日 **128 分钟 / 6 番茄 / 28 天连续 / 36 木鱼** 四瓦片与近 7 日柱状图 `25/50/1/40/75/30/128`（今日柱最高） | [`real-stats-week-zh.png`](store/screens/real-stats-week-zh.png)：月历锚点帧——Header + 完整 2026 年 12 六行月历（今日 28 高亮）+ 图例；四瓦片与周柱被锚点滚动移出视口，月历下方露出成就徽章墙标题、汇总与第一行徽章 |

| W2 零记录首屏 · 居中英雄卡与 CTA（1440×1640） |
| --- |
| ![W2 空统计首屏：还没有专注记录、引导文案与去开始第一个专注按钮](store/screens/real-stats-empty-zh.png) |
| [`real-stats-empty-zh.png`](store/screens/real-stats-empty-zh.png)：全新控制器、无播种的零数据 W2——首项即英雄卡「还没有专注记录」+ 至少 1 分钟口径的引导文案 + 全宽蓝色「去开始第一个专注」（直接接 `StatsWindowContent.onClose`，生产中关闭 W2 回到 W1）；四瓦片与近 7 日图均为 0，月历卡仍在下方。提前结束的未完成行描述用真实秒数（`0 分 12 秒 · 专注` / `0 min 12 sec · Focus`），红色「提前结束」标签保留，由 `RecordDescriptionTest` 与 `EarlyEndRecordControllerTest` 锁定 |

| W2 成就徽章墙 · 12 枚里程碑（1440×1640） |
| --- |
| ![W2 成就徽章墙：8 枚金色已解锁与 4 枚灰阶进度](store/screens/real-stats-achievements-zh.png) |
| [`real-stats-achievements-zh.png`](store/screens/real-stats-achievements-zh.png)：`frameAchievements` 锚定徽章墙卡顶 12 dp——「已解锁 8 / 12 枚」与 3×4 Canvas 自绘徽章（初次专注 / 十枚番茄 / 连续 3·7·28 天 / 木鱼百击 / 连击 x10·x25 为金色解锁；五十 / 百枚番茄 40/50、40/100 与木鱼千击 / 万击 692/1000、692/10000 为灰阶进度），状态全部由现有日志纯函数派生，无新持久化 |

头显真机截图（建议 2560×1440）、<3 分钟真实实录与 30 分钟 soak 报告仍按
[`docs/SPEC.md`](docs/SPEC.md) §11.4 与 [`docs/SOAK_CHECKLIST.md`](docs/SOAK_CHECKLIST.md)
的协议由使用者本人在 Space Pro 上执行（后者含每 5 分钟操作 / 采样表、
`dumpsys meminfo/gfxinfo/thermalservice` 命令与通过判据）；仓库目前
没有 `docs/screenshots/` 目录，也没有任何真机验收记录，本节不代表真机验收结论。
仓库另含固定种子的纯 JVM 45 模拟分钟 soak 仿真（`SoakSimulationTest`），
结果与覆盖边界见 [`docs/SOAK_CHECKLIST.md`](docs/SOAK_CHECKLIST.md) §4。

已生成的商店物料（标题「专注舱」；宽海报与方海报用首屏双栏真实帧
`real-desk-overview-zh.png` 经 `tools/make_poster.py --screenshot` 合成）：

| 宽海报 2560×1440 | 电子木鱼详情图 2560×1440 |
| --- | --- |
| ![FocusSpace 宽海报](store/poster-2560x1440.jpg) | ![电子木鱼详情图](store/detail-1.jpg) |

`store/detail-1.jpg` … `store/detail-7.jpg` 七张 2560×1440 详情图已全部由
JVM 真实 Compose 帧经 `tools/make_poster.py --detail-set` 合成（木鱼特写 →
首屏双栏 → 成就徽章墙 28 天成长线 → W2 顶部 KPI/7 日图 → 月历与徽章墙初览 →
呼吸引导 → 五轨声景），
`vibelab.yaml` 的 `detail_images` 已列满 7 项；方海报（1024×1024）、图标与
逐帧叙事表见 [`store/README.md`](store/README.md)。头显 2560×1440 真机帧仍是
可选增强，不影响当前 JVM 真实帧物料的完整性。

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
# 本地（JDK21）：Debug APK + 全部 JVM 单元测试（31 个测试类、173 个用例，
# XML 汇总 0 failures / 0 errors / 0 skipped；含 45 模拟分钟固定种子 soak 仿真、
# 统计快照缓存、音频资源生命周期、落盘并发/恢复、呼吸时序、
# i18n 中英字段 parity、Manifest 零权限门禁、音频再生成字节比对、
# 28 天演示数据播种确定性/控制器回归、12 枚成就徽章评估与
# Roborazzi Compose 商店渲染测试）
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

# Spatial 人体工学 / 反模式静态门禁（SP-ERG-002 控件间距等；spatial-lint
# 位于矩阵仓 pico-space-pro-kit-claude，不在本仓 tools/ 内）
node "$HOME/Developer/Personal/pico-space-pro-kit-claude/tools/spatial-lint/cli.mjs" \
  "$HOME/Developer/Personal/focusspace-xr" --strict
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
W2 统计窗根节点同样过滤长按重复（`repeatCount != 0`），并把 `S` 与 `Esc`
都路由到 `handleBack()`：`S` 在 W1 打开 W2、在 W2 关闭 W2（切换语义）；
物理键盘事件能否路由到独立 W2 窗口仍待 Space Pro 真机核验。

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
# 不带 --screenshot 时渲染脚本内置的 FocusSpace 品牌 mock（回退用途）：
$PY -I tools/make_poster.py
# 复现仓库内已提交的宽海报与 detail-1（嵌入真实 Compose 渲染帧）：
$PY -I tools/make_poster.py \
  --screenshot store/screens/real-desk-fish-strike-zh.png \
  --title "专注舱" --title-en "FocusSpace"
# 接入头显真机截图时把路径换成捕获文件，例如 ~/captures/w1-desk-2560x1440.png
```

`make_poster.py` 默认产出 `store/poster-2560x1440.jpg`、`store/detail-1.jpg`
与 `store/square-poster-1024.jpg`；`make_icon.py` 同时产出 `store/icon-1024.jpg`、
启动器 PNG 与 `app/src/main/res/` 下的 PXRC-R1001 三层图标 / SDF 掩码 /
`drawables_3d.xml`，并校验内接圆不透明红线。

已提交的 `store/poster-2560x1440.jpg` 与 `store/detail-1.jpg` 由
`make_poster.py --screenshot store/screens/real-desk-fish-strike-zh.png`
合成，嵌入的是应用真实 Compose UI 的 JVM 渲染帧（见上文「截图」），不是脚本
内置 mock；脚本不带 `--screenshot` 运行时才渲染自带 mock 作为回退。这些帧
并非头显真机截图；正式提交 Vibe Lab / Space Program 前，仍需由使用者本人在
Space Pro 上截取 2560×1440 真机画面，用 `make_poster.py --screenshot <capture>`
替换 detail-1 并按叙事顺序补充 detail-2..7（见 [`store/README.md`](store/README.md)）。
`vibelab.yaml` 中的 Space Program 参赛前缀、App ID、云端提交与最终表单提交
均由使用者本人完成；本仓库已配置公开 Git 远端（`origin` →
`github.com/Boulea7/focusspace-xr`），自动化流程只在本地提交、不 push、
不新增 remote 或 tag。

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
app/src/test/  JVM 单元测试（31 个测试类 / 173 个用例，全绿；含 soak 仿真）
tools/         vibelab_check、make_icon、make_poster、make_woodfish_source、
               gen_audio、gen_woodfish、rename_package 与规则 JSON
store/         提交物料（图标 / 海报 / 详情图 / 源图）
docs/          SPEC.md（实现基线）、VIBELAB_RULES.md（上架规则证据）、
               ROADSHOW.md（路演分镜 / Runbook / 评分映射 / 问答）、
               SOAK_CHECKLIST.md（30 分钟真机 soak 协议 / 风险表 / 仿真结果）
```

## 致谢

音频 CC0 作者与来源、Cloudbreath 呼吸内核来源 commit、OFL 字体与 PICO 平台
图标集的许可台账见 [`ASSET_CREDITS.md`](ASSET_CREDITS.md) 与
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)。
