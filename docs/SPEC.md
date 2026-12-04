# FocusSpace 专注舱 — 仓库规格（SPEC）

> **版本** v0.1（2026-12-04）· **状态** 实现基线：代码与本文冲突时，先改本文再改代码。
> **来源** 本文由调研长规格 `docs/clones/focusspace-SPEC.md`（701 行，pico-space-pro-kit-claude）压缩而成；功能范围以长规格为准，本文件是仓库内实现、测试与验收的压缩基线。
> **平台** PICO Space Pro（B3110 / PICO OS 6 / Android 16，SM8850P）；PICO Spatial SDK **6.3.4**（Kotlin Spatial Compose；Kotlin 2.1.20 / AGP 8.13.2 / Gradle 8.13；compileSdk/targetSdk 35、minSdk 32、仅 arm64-v8a、16 KB 页对齐）。
> **坐标** 包名 `io.github.boulea7.focusspace`；桌面标签「专注舱 / FocusSpace」；仓库 `github.com/Boulea7/focusspace-xr`（公开）；产品代码与原创素材 **MIT**。
> **节点** PICO Space Program 中国区提交截止 **2026-12-19 09:00（UTC+8）**；遵循 Vibe Lab「一仓一应用、仓库根即 Gradle 根、工程内只有一个 Application module」。
> **输入与权限** 系统眼动 hover + 裸手捏合为主，手柄射线与物理键盘为等价通道；**不申请** `INTERNET` 及眼动/手部追踪、相机、麦克风、存储、通知等任何运行时权限（Manifest 零 `uses-permission`，仅 `uses-feature android.hardware.vr.headtracking required="false"` 与 meta `pico.spatial.use_experimental_api=1`）。
> **视觉基线** 白色液态玻璃（白瓷 Glass v1 令牌配方，与仓内 `tokens/SpatialTokens.kt` 一致）+ 原创暖木色木鱼；调研长规格中的深靛舱体配色为早期提案，**不落地**。

---

## 1. 一句话

**FocusSpace 专注舱是一款离线、无账号、无数据收集的 PICO 空间专注工具：番茄钟（25/5、50/10 预设与 1–120 分钟自定义，每 4 个专注块一次长休）为骨架，叠加五轨可任意混音的白噪音景，并把主面板最大的可交互件做成「注视木鱼、捏合即敲」的电子木鱼（合成木鱼声、回弹、暖金光效、短触觉、计数与 2 秒连击）；独立第二窗口呈现专注统计，番茄休息环节可选复用云息 Cloudbreath 纯 Kotlin 呼吸内核快照的呼吸引导。**

三个体验支柱：真实闭环的番茄轮次状态机；可任意叠加的本地多轨声景；评审一眼看懂的木鱼名场面。双窗联动、全离线、MIT 开源。

## 2. 目标用户与场景

**目标用户**

1. 有番茄钟/专注习惯的中文用户（手机端 Forest、潮汐、Noice 等形态参照），希望在头显里以更大、更沉浸且不占手的方式完成 25 分钟专注。
2. PICO Space Pro / Vibe Lab 用户与 Space Program 评委：在 Shared Space 中与真实房间、其他应用并存，看重原生多窗、眼手交互与完成度。
3. 电子木鱼 meme 品类的空间化用户：要「敲得起来、敲得爽、有计数」的减压玩具。
4. 长时间佩戴与无障碍敏感用户：需要大字号、实底高对比、减少动效，以及纯眼手 / 纯手柄 / 纯键盘的完整等价路径。

**核心场景（每步界面状态见 §5）**

- **书桌专注**：坐姿，W1 停在正前方约 1.5–2 m；默认 25/5、雨通道 40%、木鱼清亮音色；捏合「开始专注」后计时环走动、雨音 800 ms 淡入，专注中随时敲木鱼。
- **轮次与休息**：每 4 个专注块自动长休 15 分钟（轮数 2/4/6 可选）；短休可选方块 4-4-4-4 / 4-7-8 / 共振呼吸引导，相位环跟随。
- **统计反馈**：随时打开 W2，四大数字、近 7 日柱图、月历打卡、最近记录与 W1 同次刷新。
- **减压敲击**：连续捏合木鱼 50 次，计数 / combo / 光效 / 触觉 / 音色每次一致；当日敲击数杀进程保留。
- **离线与评审**：飞行模式或无网络环境下，配置→计时→声景→木鱼→统计→设置全流程可用；冷启动到主面板可交互 ≤ 3 s。

**内容合规边界**：木鱼定位为减压玩具与计数工具，不出现经文、法事、宗教符号或宗教化文案；浮动反馈只用「+1」「连击 xN」等中性游戏化语言；木鱼为原创暖木造型，不复制任何现有品牌素材或特定法器。

## 3. 对标与差异化

只做功能形态对比，不复制任何对标应用的代码、素材、图标、文案或名称；对标产品名仅出现在本文对比表与 IP 门禁白名单中。

| 对标（仅功能对标） | 公开事实（2026-12-04 调研口径） | FocusSpace 对策 |
| --- | --- | --- |
| PICO 国区冥想/放松付费品（冥想VR、好心情冥想 ¥39.9、宁静心屿 ¥11.9/约 2.13 GB、华夏 VR 放松） | 推荐率 14%–65%；差评集中「全景视频冒充内容」「就是一张图」「动不了 / 手柄消失 / 进不去」；部分停更 | 原生 Spatial Compose + PICO design 控件；眼手/手柄/键盘三通道等价；冷启动 ≤3 s；30 分钟 soak 崩溃门禁；无视频大包，APK 目标 ≤40 MB |
| 「非同梵响」电子木鱼（¥3.9，4 评） | 1 星「木鱼为什么拿不起来」；长评求加音色、优化敲击手感、增加计数 | 木鱼是 W1 最大交互件（≥240 dp 包含形状）：注视 hover + 捏合即敲，声/光/触觉/计数/combo 每次一致；3 种音色；计数进 W2 |
| PICO/Quest/Vision Pro 计时品类 | 国区 14 个计时关键词零相关命中；Quest Pomodoro 0 款；Vision Pro 16 款 $0.99 僵尸计时器 | 番茄状态机 + 轮次长休 + 双窗统计 + 声景/木鱼组合；原生双窗满足大赛多窗口要求 |
| TRIPP 等订阅冥想（4.1/2330 评） | 全沉浸 3D 课程、重内容、重订阅 | 不做课程/订阅/Full Space；Planar 面板与真实房间并存、秒开、免费开源；呼吸仅为休息可选层 |
| 手机端番茄/白噪/木鱼 App（Forest、潮汐、Noice） | 体验分散在多个 App、需手持或放置手机 | 一个空间面板内完成计时 + 混音 + 木鱼 + 统计；Noice（GPL-3.0）只参考混音交互思路，严禁拷代码 |

**差异化要点**：① 原生双窗 + Augment 胶囊的空间信息架构，而非手机 UI 拉伸的单面板；② 每个功能都是真实闭环（时间戳计时、多 MediaPlayer 混音、SoundPool 连击、JSON 落账），无贴图/视频冒充；③ 木鱼名场面在评审 3 分钟内可走完且三通道等价；④ 全离线、零权限、MIT 开源、CC0/自合成音频，并有 30 分钟稳定证据；⑤ 呼吸数学与已完成云息同款纯 Kotlin 内核（随仓 JVM 测试），但两产品保持独立仓库、独立应用、不合并。

**评委可逐项验证的功能等价清单**：番茄预设/自定义与开始/暂停/继续/放弃/跳过；专注轮次与长休；阶段提示音 + 触觉；五轨独立开关与音量任意混音；木鱼捏合敲击（声/光/触觉/计数/combo/3 音色/缩放）；当日与历史统计（专注分钟、番茄数、连续天数、木鱼数、7 日图、月历、最近 20 条）；休息可选三模式呼吸；主窗 + 统计窗 + 设置 Subwindow + 状态胶囊；中英即时切换；全离线无权限；30 分钟连续运行。

## 4. 视觉与交互基线

### 4.1 白色液态玻璃令牌（唯一令牌源 `tokens/FocusTokens.kt`，落地 Glass v1 配方）

- **材质**：主窗暖奶白玻璃 `#DBFCFAF5`（约 86% 不透明）/ 模板 `GlassWindow #F8FFFFFF`；内卡用更高白度或 `#B8FFFDF8`（约 72%）；胶囊/铬件 `#CCFFFFFF`。一个视图层级只有一层承载玻璃，内部卡片靠白度差 + 暖灰发丝线 `rgba(94,82,64,.14)` 区分（no glass-on-glass）。
- **边是光不是框**：所有玻璃面用 1–1.5 dp、138° 渐变反光边（左上近白硬高光 → 中段近透明 → 右下暖反弹，`EdgeLight`/`RimLight`）+ 左上柔光箱 `FaceLight` + 暖调浅投影；**全工程禁止 `#000000`/`#111111`/深灰实色描边**（lint/grep 门禁；高对比模式也只用暖发丝级边线）。
- **文字**：主 `#23201A`、次 `#4C463C`、弱 `#6B6354`（在 86% 奶白玻璃压最暗房间底色上对比 ≥4.5:1，口径见 Glass v1）；任何新增文字色必须过 WCAG 4.5:1。
- **专注主色**：`Accent #2E5BFF`（按压 `#1F47D6`，面上白字），柔底 `#E8EEFF`；用于主 CTA、计时环进度、今日柱、选中分段、焦点环。
- **Glass v1 契约登记（2026-12 营销色温收敛）**：Glass v1 的材质配方（暖奶白玻璃填充与透明度、1–1.5 dp 138° 渐变反光边、暖调投影、≥60 dp 热区、暖墨文字色阶与圆角/阴影）在本仓 **1:1 沿用**，唯一强调色由 Glass v1 规范陶土 `#C05F3C` 改编为专注蓝 `#2E5BFF`（`tokens/FocusTokens.kt` 的 `Accent`）。商店海报 / detail 营销层（`tools/make_poster.py`）同样向暖纸玻璃收敛：画框 2 px 蓝内边 alpha 60→28（`FRAME_INNER_ACCENT_ALPHA`，4 px 白色反光边保留）、背景冷蓝停止色降饱和（`BG_BOTTOM (233,240,255)→(238,241,250)`，B-R 色差 22→12）、同心环 ACCENT alpha 降约一档、JPEG 起始质量 90→92；契约由 `tools/test_poster_palette.py` 锁定。
- **木鱼专属色**：木色渐变亮 `#D9A066` → 主木 `#C98A4B` → 暗木纹 `#8F5E33`；敲击光环/光粒暖金 `#E8A94E` / `#FFC46B`（光效色，不用于小字与边框）；combo ≥5 时光效增强一档。
- **语义色**：完成/成功松绿 `#3F7A5B`（柔底 `#E3F2E8`）；危险 `#B2402F`（柔底 `#F7E7E3`），仅用于「结束并记录」等破坏性语义。
- **几何与字号**：同心圆角 窗 32 / 面板 22 / 控件 16 / 胶囊 999 dp；正文 ≥17 sp Medium、元信息 ≥15 sp；大数字 34 sp 以上；所有可点命中区 ≥ **60 dp**、相邻控件间距 ≥16 dp、破坏性操作间距 ≥24 dp。
- **动效**：克制弹簧（`DampingRatioNoBouncy` + `StiffnessMediumLow`）；木鱼回弹 180 ms（scale 1→0.94→1，新敲击重启不排队）；光环粒子约 500 ms 消亡；`reduceMotion` 时回弹降为 80 ms 线性、粒子/弹簧/凝视光斑全部降级为一次 alpha 闪烁。

### 4.2 输入总原则

- 主路径全部使用 `com.pico.spatial.ui.design` 的 Button/IconButton/Slider/Switch/分段控件：内置系统空间输入链，注视/射线聚焦驱动 hover 与 PICO 指示，裸手捏合或手柄扳机触发 `onClick`，**无需自写手势即可走通注视 + 捏合**。不确定的 Spatial API 先查 `wordspace-xr/docs/dev/SPATIAL_API_NOTES.md` 已验证用法，不凭空写。
- 视线扫过任何控件 **零震动、零音效、零资源加载**；触觉只在刻意提交与木鱼敲击时触发（复用云息 `SpatialHapticFeedback` 的零 hover 震动配置）。
- 三通道（裸手眼手 / 手柄 / 物理键盘）对每个主流程等价；无键盘手柄时眼手完整，反之亦然。
- 不申请眼动/手部运行时权限、不读眼动或关节数据；木鱼自定义缩放只消费 Compose 面板指针事件。
- 图标只用自绘 VectorDrawable/Canvas（木鱼、雨滴、林鸟、风、噪声、音符、图表）与 PICO 6.3.4 内置 `PicoIcons`；**禁止 emoji 当图标**；MVP 不引入 Lucide/Phosphor/Material 图标包。

## 5. 核心体验流程（注视 + 捏合，逐步界面状态）

### 5.1 三分钟主流程总览

```
启动 W1（白色液态玻璃专注舱；默认 25/5、雨通道 40%、木鱼清亮音色）
 →（可选）注视分段/滑块，捏合配置时长与轮次
 →（可选）捏合声景开关、拖拽音量，五轨任意叠加
 → 注视「开始专注」捏合（或 Space）→ 计时环走动、雨音 800ms 淡入、胶囊显示「专注中 mm:ss」
 → 专注中随时注视木鱼捏合敲击：回弹 + 暖金光环光粒 + 短触觉 + 合成音 + 计数 + 2s combo（或 K）
 → 25:00 到：满环 → 完成面板 + 轻铃 + 成功触觉 + 写 FocusSession + W2 数字刷新
 → 自动进入短休 5:00：可选开「呼吸引导·方块」，相位环/相位文字跟随
 → 每 4 个专注块后自动长休 15:00（可跳过休息推进）
 → 随时捏合顶部「统计」开 W2：四数字/7 日图/月历/记录同次更新
 → 暂停/结束走确认卡；Esc 按优先级逐层关闭
```

### 5.2 S0 启动与首屏

1. `FocusApplication.onCreate` 建进程级 `FocusController`（`StateFlow<FocusState>` 单例）；IO 线程加载 `FocusSettings`（SharedPreferences）与 `focus-log.json`（主文件 → `.bak` → 默认）；首帧即渲染默认配置与木鱼矢量，**不阻塞首帧**。
2. W1 自上而下：顶栏（品牌「FocusSpace 专注舱」+「统计」按钮带 W2 状态点 +「中/EN」语言切换 + 设置齿轮）；配置区（时长分段 `25/5` `50/10` `自定义`、轮次 `2/4/6`、长休开关与分钟）；中央计时环（环内 `mm:ss` + 阶段文案 + `第 n/4 轮`）；木鱼区（大木鱼 + 今日 N 击 + combo + 三音色分段 + 缩放控件）；声景区（5 通道行）；底部主 CTA「开始专注」+ 次按钮「结束」；底部 Augment 胶囊同步。
3. 首启配置区下显示一行可关闭引导：「注视按钮会高亮，捏合即可操作；敲一敲下面的木鱼试试」；不遮罩、不阻断、不弹权限框。
4. 系统空间输入服务异常时，控件仍可经手柄/键盘操作，不出现「进不去」。

### 5.3 S1 配置番茄钟

1. **分段选择**：注视「25/5」→ 系统 hover 高亮（`spatialHoverEffect`）→ 捏合选中，一次确认短触觉；选中态专注蓝实底 + 渐变 rim + `semantics` 选中状态。RUNNING 中时长/轮次控件禁用并标注「下次专注生效」（当前会话沿用旧配置）。
2. **自定义**：捏合「自定义」展开两个滑块（专注 1–120 分钟、短休 1–30 分钟，步进 1；长休 5–60、默认 15）；注视滑块拇指捏合并拖拽（裸手面板指针 / 手柄射线），数值与数字即时更新，松手提交并原子持久化；聚焦滑块后键盘 `←/→` ±1（Shift ±5）。滑块高 ≥60 dp。
3. 配置经 Controller reducer 更新 `FocusSettings` 并即时持久化；杀进程恢复上次配置。非法输入 clamp 到区间，错误用行内完整句子提示（如「自定义时长须在 1–120 分钟之间」），不弹打断式对话框。

### 5.4 S2 开始 / 暂停 / 完成（计时主流程）

1. **开始**：注视主 CTA「开始专注」→ hover → 捏合（或聚焦后 `Space/Enter`、手柄扳机）→ `PomodoroEngine.start()` 进入 RUNNING；确认触觉；已启用声景 800 ms 淡入；CTA 变「暂停」，「结束」可用；Augment 胶囊显示「专注中 · 24:59 · 今日 n 番茄 · m 击」。
2. **计时呈现**：主线程 200 ms tick 调 `engine.tick(nowMs)` 并驱动重绘；环进度与 `mm:ss` 都是引擎时间的纯函数（运行截止时间戳 + 暂停剩余模型），tick 只驱动绘制；每整分钟数字跳变，不做逐秒动画噪音。
3. **暂停**：捏合「暂停」/ `Space` → PAUSED，环与数字冻结不跳变；声景 `pause()` 保留位置；**木鱼仍可敲击、计数照常**；CTA 变「继续」；继续按冻结剩余重建截止时间，环无缝接续，声景淡入恢复。
4. **自然完成**：到点 COMPLETED：环收敛满环后切完成面板（「本次专注完成 · 25 分钟 · 本轮第 1 个番茄」），播完成轻铃 `complete_jingle` + 成功触觉；`FocusLogStore` 原子写 `FocusSession(completed=true)`；按轮次规则自动进入短休/长休，休息倒计时开始，声景保持或按设置淡出。
5. **提前结束**：点「结束」→ W1 内确认卡：「结束本次专注？已专注 X 分 Y 秒，将记入统计。」主按钮「继续专注」，柔红语义次按钮「结束并记录」（与主按钮间距 ≥24 dp）；确认后写记录：`actualSeconds ≥ 60` 计专注分钟与打卡，`<60 s` 留记录但不计分钟、不点亮。
6. **跳过规则**：休息中可「跳过休息」；专注中**不提供**「跳过专注并计完成」（防统计注水），只能走「结束并记录」。

### 5.5 S3 电子木鱼敲击（核心名场面）

1. 木鱼区为 W1 内大包含形状（视觉直径约 300–420 dp，随窗宽约束缩放，最小 260 dp；组件整体 ≥240 dp 热区）；注视木鱼任意位置出现 hover 高亮与轻微上浮，`semantics` 描述「敲击木鱼，当前今日 N 次」。
2. 触发通道：裸手捏合 / 手柄射线扳机 / 全局 `K` / 木鱼聚焦时 `Space`。每次敲击产生固定五反馈：① `SoundPool` 播放当前音色（低延迟，与 UI 点击音分通道）；② 木鱼 180 ms 回弹缩放（新敲击取消旧动画重启）；③ 敲击点扩散一圈暖金光环 + 6–8 个光粒（Canvas，约 500 ms 消亡；减动效降级一次 alpha 闪烁）；④ ≤20 ms 短触觉（约 45 Hz/180 Hz/18 ms，受触觉开关控制，不可用静默）；⑤ 计数 +1、今日/累计更新，2 秒连击窗口内 combo +1 并在木鱼上方显示「连击 xN」（combo ≥5 光效增强一档）。
3. 计数统一经 Controller 单例与 `FishStats` 纯函数聚合；W2 打开时同帧重组刷新；快速连捏 20 次独立触发、不排队、不丢计。
4. 音色切换：木鱼旁三个分段（清亮 / 低沉 / 引磬轻叮），捏合切换并即时试敲一声，选择持久化。
5. 异常兜底：SoundPool 加载/播放失败时仍有光效、触觉与计数，logcat 记录但不崩溃；触觉服务不可用 try/catch 静默。

### 5.6 S4 声景混音

1. 声景区 5 行：雨、林鸟、风（3 条 CC0 ogg，复制自 pico-asset-library 已登记文件）、白噪、棕噪（`tools/gen_audio.py` 固定种子离线生成无缝循环 WAV，本项目 MIT）；每行 = 自绘线性图标 + 中文名 + PICO `Switch`（≥60 dp 热区）+ 音量滑块（仅开启时可用）。
2. 捏合开关：对应 `MediaPlayer` 800 ms 淡入 / 淡出后暂停；开关与音量（0–1，UI 百分比）写入 `FocusSettings`；多通道任意叠加。拖拽音量实时 `setVolume`，松手持久化；键盘聚焦滑块 `←/→` ±5%（Shift 加倍）。
3. 音频焦点：`AudioManager.OnAudioFocusChangeListener` 处理抢占——`AUDIOFOCUS_LOSS_TRANSIENT` 暂停全部通道并保留位置，`AUDIOFOCUS_GAIN` 后按原开关状态 800 ms 淡入恢复，`AUDIOFOCUS_LOSS` 永久停止；不申请音频权限。
4. 循环接缝用周期化噪声 + 首尾交叉淡化生成；脚本可复现，产物入库。

### 5.7 S5 木鱼缩放与窗口缩放

- **木鱼双手缩放（增强，非验收硬门禁）**：木鱼区 `detectTransformGestures` 双指/双手张合，`fishScale = (fishScale * zoom).coerceIn(0.8f, 1.4f)`，以手势中心为锚作用于 Canvas 尺寸与光环半径，松手持久化；手势仲裁：单击/单捏 = 敲击，双指变换 = 缩放。等价单通道：木鱼旁「A− / 百分比 / A＋」按钮与滑块（步进 0.05）、键盘 `[`/`]`。Day6 真机 spike 确认裸手双手捏合是否映射 Compose 多指针，结论回写本文；不申请手部追踪权限自研关节手势。
- **窗口缩放/移动（系统能力，不自己实现）**：W1/W2 移动用系统标题栏拖拽，缩放用系统角部缩放柄；`WindowContainer` 声明 `resizeType=Automatic` 与最小尺寸（W1 ≥ 880×600 dp、W2 ≥ 640×720 dp）；W1 布局 `weight` + bounded 滚动兜底，任意允许尺寸下木鱼区与主 CTA 始终可达。

### 5.8 S6 休息呼吸引导（复用云息内核）

1. 进入短休/长休时，计时环区域切换休息态，显示「呼吸引导」开关（默认关；设置可改默认开）与三模式分段：方块 4-4-4-4（默认，吸/屏/呼/屏各 4000 ms）、4-7-8（吸 4000 / 屏 7000 / 呼 8000）、共振（吸 5500 / 呼 5400，约 5.5 次/分）。
2. 开启后由 vendored `BreathTimeline.frame(mode, activeElapsedMs, plannedMs)` 以休息剩余时长为 `plannedMs` 驱动 FocusSpace 自己的相位环；`BreathMotion.fullness(...)` 映射环的缩放/明暗（不是云团形变）；相位文字「吸气/屏息/呼气」+ 相位秒数走双语键表；相位切换且提示音开时播 `cue_bell.ogg`。
3. 呼吸层与休息倒计时并行但互不驱动；暂停休息两者一起冻结；休息结束呼吸自动停止并回到下一专注配置。关闭呼吸时休息流程与普通倒计时完全相同。

### 5.9 S7 统计窗与 S8 返回

- **S7**：W1「统计」捏合 → `LocalSpatialNavigator.openWindowContainer("focus_stats", …)` 打开固定 id 单例 W2；首帧读同一 `FocusController.state`，空库时柱图全 0、月历显示空态「完成第一次专注后，这里会出现统计」；月历 `‹ 2026 年 12 月 ›` 两个 60 dp 翻月按钮（不可翻到当前月之后）；最近记录 `LazyColumn` bounded 高度、最多 20 条；W2 内「关闭」调 `closeWindowContainer`；状态经 StateFlow 自动刷新，无刷新按钮。
- **S8 返回优先级**（`BackHandler` + `OnBackInvokedCallback`；Activity `configChanges` 全配置不重建、`launchMode=singleTask`）：W2 获焦时 Esc/手柄 B 先关 W2；W1 内依次为 设置 Subwindow → 确认卡 → 完成面板（返回 READY 配置态）→ RUNNING 中弹结束确认 → 根页面再返回 = 系统关闭应用。手柄 B/Y 与 Esc 走同一处理器；`Application.onStop` 强制落盘。

### 5.10 输入等价映射表

| 操作 | 裸手眼手 | 手柄 | 物理键盘 |
| --- | --- | --- | --- |
| 控件/分段/开关/窗口 | 注视 hover + 捏合 | 射线 + 扳机 | Tab + Enter/Space |
| 计时开始/暂停/继续 | 主 CTA 捏合 | 扳机 | `Space`/`Enter` |
| 木鱼敲击 | 注视木鱼 + 捏合 | 射线指木鱼 + 扳机 | `K` 全局；木鱼聚焦时 `Space` |
| 木鱼缩放 | 双手张合（增强，真机验证映射） | 双指变换（增强） | `[`/`]` 或缩放滑块方向键 |
| 滑块 | 捏合拇指拖拽 | 射线拖拽/摇杆 | 聚焦后 `←/→`（±1 或 ±5%，Shift 加倍） |
| 统计窗 | 顶部「统计」 | 按钮 | `S` 开 / `Esc` 关 |
| 设置 | 齿轮按钮 | 扳机 | `G` 开 / `Esc` 关 |
| 结束/确认/返回 | 「结束」+ 确认卡/系统返回 | B/Y | `Esc` 同一返回处理器 |
| 语言切换 | 顶栏「中/EN」 | 按钮 | Tab 到按钮 Enter |

纯键盘验收全流程：启动 → 配置 1 分钟自定义 → 开始 → `K` 连敲 10 次 → 暂停 → 结束并记录 → `S` 开统计窗核对。纯眼手、纯手柄路径各走一遍同等流程。

## 6. 窗口结构（满足 Space Program 多窗口要求）

纯 Planar 面板应用，**不使用 Stage/Full Space**；W1 主控制台 + W2 独立统计窗 + 设置 Subwindow + Augment 胶囊，四表面同进程同单例。

| 表面 | 形态 / id | 尺寸 | 角色 |
| --- | --- | --- | --- |
| **W1 专注控制台** | Manifest `MainPlanarWindow`，`Form.Planar`，`materialbackground=1` | 默认 1120×720 dp，可移动/缩放（最小 880×600） | 配置、计时环、木鱼、声景、主控制、应用入口 |
| **W2 专注统计窗** | 独立 `WindowContainer(id="focus_stats")`，`resizeType=Automatic`，`WindowContainerSize(720,820)`，`enableMaterialBackground=true` | 720×820 dp（最小 640×720） | 四大数字、7 日柱图、月历、最近记录；稳定 id 单例 |
| **设置 Subwindow** | `Subwindow(Placement.Right, 360.dp)`，`followViewpoints={Front,Left/Right}` | 360 dp | 语言、无障碍、触觉/音效、木鱼音色/缩放、呼吸默认、清空统计、关于/许可 |
| **Augment 胶囊** | `window.Augment` Bottom 锚点 | 视野下方玻璃胶囊 | 阶段 + `mm:ss` + 今日番茄/木鱼 + 语言快捷切换 |

W1 信息架构（单屏 + bounded 滚动兜底，不设双 TabBar，避免重复导航）：

```
┌ FocusSpace 专注舱 ················ [统计●] [中/EN] [设置] ┐
│ 时长 (25/5)(50/10)(自定义)  轮次 (2)(4)(6)  长休 15      │
│            ┌──────── 计时环 Canvas ────────┐              │
│            │            24:59             │              │
│            │       专注中 · 第 1/4 轮     │              │
│            └─────────────────────────────┘              │
│  ┌──────── 木鱼区（原创 Canvas 木鱼 + 光环）──────────┐   │
│  │        今日 128 击 · 连击 x6  音色 清/沉/磬       │   │
│  └────────────────────────────────────────────────┘   │
│  声景 雨[开 40%] 林鸟[关] 风[关] 白噪[关] 棕噪[关]     │
│            [ 开始专注 / 暂停 ]        [ 结束 ]          │
└ Augment：专注中 24:59 · 今日 1 番茄 · 128 击 ─────────┘
```

W2 内容：四个大数字卡（今日专注分钟 / 今日完成番茄 / 连续打卡天数 / 今日木鱼）；近 7 天柱状图（自绘 Canvas，柱顶数值 + 今日柱专注蓝、其余蓝低透明，**不仅靠颜色**）；当月 42 格月历（按分钟五档填充 + 对勾，今天渐变 rim）；最近 20 条记录（日期、`25 分钟·专注`、完成/提前、声景组合）。

**状态共享与生命周期**：

```
FocusApplication
└─ FocusController（app 单例；StateFlow<FocusState>；主线程 200ms Handler tick；单线程 IO Executor）
   ├─ FocusSettingsStore  SharedPreferences("focusspace_settings")
   ├─ FocusLogStore       filesDir/focusspace/focus-log.json（原子写 + .bak + corrupt 隔离）
   ├─ FocusStats/FishStats 纯函数（streak / 7 日聚合 / 月历格 / 连击，JVM 测试）
   ├─ PomodoroEngine      纯 Kotlin 时间状态机（Clock 注入）
   ├─ breath/             vendored 云息内核：BreathPatterns/BreathTimeline/BreathMotion/Clock
   ├─ SoundscapeMixer     5 通道 MediaPlayer + 合成噪声资产
   └─ WoodfishPlayer      SoundPool + 3 个合成 WAV
W1 FocusDesk / W2 StatsWindow（只读 collect）/ SettingsSubwindow / Augment
   ── 全部 collect 同一 FocusState，只发 intent，不持数据副本
```

W2 容器声明不自动打开，由 W1 经 `LocalSpatialNavigator` 按需打开固定 id；禁止在 Composable 点击回调里 `new` 容器。验收：W1/W2 可同时在 Shared Space 可见并操作；W2 反复开关 30 次后 `dumpsys window` / `dumpsys activity activities` 中窗口与 Activity 数恒定、无重复容器。语言切换只改 `FocusI18n.language` StateFlow 触发重组，不调 `AppCompatDelegate.setApplicationLocales`、不重建 Activity。

## 7. 数据模型与持久化

不引入 Room/DataStore/序列化插件：设置走 SharedPreferences，业务数据走 `filesDir/focusspace/focus-log.json`（org.json + java.io，原子写）。`android:allowBackup="false"`，数据不进系统云备份，卸载即清除。

`focus-log.json`（`schemaVersion=1`）结构：

```json
{
  "schemaVersion": 1,
  "updatedAtEpochMs": 1796349600000,
  "sessions": [{
    "id": "fs-20261204-1796349600000",
    "date": "2026-12-04",
    "kind": "focus",
    "roundIndex": 1,
    "cycleIndex": 1,
    "plannedMinutes": 25,
    "actualSeconds": 1500,
    "completed": true,
    "startedAtEpochMs": 1796348100000,
    "endedAtEpochMs": 1796349600000,
    "soundChannels": {"rain": 0.4, "birds": 0.0, "wind": 0.0, "white": 0.0, "brown": 0.0},
    "fishTaps": 12
  }],
  "fishTapsByDate": {"2026-12-04": 128},
  "bestComboByDate": {"2026-12-04": 17}
}
```

- `kind` 取值 `focus` / `short_break` / `long_break`；休息段只记录、不计专注分钟。`date` 为设备本地时区 `yyyy-MM-dd`。
- `completed=true` 仅当专注块活跃时长达到计划值（自然完成）；提前结束为 `false`。提前结束且 `actualSeconds ≥ 60` 仍计专注分钟与打卡日；不足 60 s 留记录但不计分钟、不点亮（沿用云息 60 s 规则）。
- 木鱼每次敲击更新内存聚合；写盘合并 300 ms，并在 `Application.onStop` 强制落盘；连击窗口 2000 ms。
- **原子写与恢复**：写 `focus-log.json.tmp`（flush + `fd.sync()`）→ 旧主文件复制为 `focus-log.json.bak` → 同目录 rename；读取顺序主文件 → `.bak` → 主备皆坏则把坏文件改名 `focus-log.corrupt-<epochMs>` 隔离、以空库启动并在 W1 顶部状态条提示 `store_corrupt`，不崩溃。`am force-stop` 后记录不丢。

**统计口径（纯函数，JVM 测试锁定）**：今日专注分钟 = 当日 `kind=focus` 且 `actualSeconds≥60` 记录的 `floor(sum(actualSeconds)/60)`；今日番茄数 = 当日 `completed=true` 专注块数（提前结束不计番茄，防注水）；`streak` = 从今天向前连续存在 ≥60 s 专注段的日期数（今天无记录但昨天有则从昨天起算，断签即止，跨月正确）；近 7 日含今天 7 个本地日期键，0 也画柱并标数值；月历 42 格按当日分钟五档填充（0 / 1–24 / 25–49 / 50–99 / ≥100）+ 对勾；最近记录取 sessions 倒序前 20 条。设置内「清空全部统计」需确认卡 + 24 dp 破坏性间距，删除 JSON 与 `.bak` 并重置内存仓库，不影响设置项。

**设置键（SharedPreferences `focusspace_settings`，均有默认值）**：`locale`（`zh-CN` 默认 / `en-US`）、`reduceTransparency`(false)、`textScale`(1.0；大档 1.15，令牌预留 1.3)、`reduceMotion`(false)、`hapticsEnabled`(true)、`cueSoundEnabled`(true)、`cueVolume`(0.35)、`woodfishTimbre`(`clear` 默认 / `deep` / `bell`)、`fishScale`(0.8–1.4，默认 1.0)、`breathEnabledDefault`(false)、`breathMode`(`box` 默认 / `478` / `resonant`)、`focusPreset`(`25` 默认 / `50` / `custom`)、`customFocusMin`(25，1–120)、`customShortMin`(5，1–30)、`longBreakEnabled`(true)、`longBreakMin`(15，5–60)、`roundsBeforeLong`(4，可选 2/4/6)，以及 5 通道各自 `sound_<ch>_enabled` 与 `sound_<ch>_volume`（rain 默认开、0.4；其余默认关、0.5）。

**离线与网络边界**：Manifest 不声明 `INTERNET`，应用在技术上无法发起网络连接；CI grep 门禁确认 main 源码无 `HttpURLConnection/OkHttp/Retrofit/Firebase/Bugly/Sentry/Analytics`（注释/文档除外）。无账号、登录、云同步、排行榜、崩溃/分析 SDK、广告、远程字体/音频/图片；全部音频随 APK 分发。`PRIVACY.md` 以简体中文如实填写，与商店隐私问卷口径一致。

## 8. 音频与触觉

**资产（全部本地，位于 `app/src/main/assets/audio/`；`.ogg/.wav` 加入 `androidResources.noCompress`）**：

| 资产 | 来源 / 许可 | 用途 |
| --- | --- | --- |
| `ambient_rain.ogg` / `ambient_birds.ogg` / `ambient_wind.ogg` | 复制自 pico-asset-library 已登记 CC0-1.0（OpenGameArt「30 CC0 SFX Loops」rubberduck；Freesound #427085 Black_River_Phonogram；Freesound #638434 The_Isot_is_Back），与云息同文件 | 雨 / 林鸟 / 风循环声景 |
| `cue_bell.ogg` / `complete_jingle.ogg` | CC0-1.0（Freesound #846674 NikoletB；Freesound #619840 CogFireStudios） | 阶段切换轻铃 / 完成音 |
| `white_noise.wav` / `brown_noise.wav` | `tools/gen_audio.py` 固定随机种子离线生成无缝循环 WAV，本项目原创 MIT | 白噪 / 棕噪通道 |
| `woodfish_clear.wav` / `woodfish_deep.wav` / `woodfish_bell.wav` | `tools/gen_woodfish.py` 用正弦音高下滑 + 指数衰减 + 短噪声敲击头离线合成，16-bit 单声道、每个 <60 KB，MIT | 三种木鱼音色 |

复制的 CC0 文件必须在仓内 `ASSET_CREDITS.md` 逐条重新登记路径 / 原始 URL / 作者 / 许可 / 复制日期，与实际文件一一对应；自合成脚本仅用 Python 标准库、固定种子可一键再生成并与入库产物比对。不引入任何第三方录音或 GPL/LGPL/AGPL/CC-NC 素材；Noice 代码严禁复制。

**播放与触觉架构**：`SoundscapeMixer` 持有 5 个 `MediaPlayer` 循环通道，启动 800 ms 淡入、暂停保留位置、恢复淡入、在通道开关/`DisposableEffect`/`onStop` 时 release 或复用释放；`WoodfishPlayer` 用单个 `SoundPool`（`maxStreams ≥ 8`）加载 3 个木鱼 WAV，保证快速连敲 20 次不丢拍、不耗尽流、不叠加爆音。触觉经复制自云息的 `SpatialHapticFeedback`（MIT）发短脉冲：木鱼敲击约 45 Hz/180 Hz/18 ms，确认选择约 32 Hz/220 Hz/14 ms；不走 Android `Vibrator`，故无需 `VIBRATE` 权限；设置可关，无运行时环境 try/catch 静默。提示音开关与音量独立于木鱼音色。

## 9. 无障碍与国际化

- **命中与布局**：所有可点元素 ≥60 dp 命中区（`SpatialTokens.HitMin` / `spatialHitTarget()` 强制）、相邻间距 ≥16 dp、破坏性操作间距 ≥24 dp；所有可点元素有 `contentDescription`/`semantics`（含选中态与当前计数）；大字号档下按钮与计数不截断、不重叠；W1 在任意允许窗口尺寸下主 CTA 与木鱼始终可达。
- **降低透明度 / 实底高对比**：设置开关 `reduceTransparency`（默认关 = 高不透明奶白玻璃）；开启后所有玻璃面改不透明实底（`spatialGlassSurface(opaque=true)`）并强化文字与边线对比，即「实底高对比面板」。
- **大字号**：设置提供「标准 / 大」两档（`textScale` 1.0 / 1.15，令牌预留 1.3）；字号走 `FocusTokens` 缩放，大档下全 UI（含 W2 数字与月历）不截断。
- **减少动效**：`reduceMotion` 开启后关闭粒子、弹簧过冲与凝视光斑，木鱼回弹降为 80 ms 线性、光环降级一次 alpha 闪烁。
- **对比度与非颜色编码**：文字色值按 WCAG 审查 ≥4.5:1（大文本可按 3:1），Day8 真机对比度走查并记录；图表/状态不仅靠颜色（柱顶数值、月历对勾、按钮文字标签、开关状态）。
- **手柄 / 键盘等价**：见 §5.10 映射表；纯键盘与纯眼手全流程均为验收项；滑块支持方向键微调；返回优先级统一到同一 `BackHandler`。
- **中英双语**：默认中文、可切英文，切换即时生效且不重建 Activity/窗口；所有 Kotlin UI 文案经 `i18n/FocusStrings` 双语数据类 + `FocusI18n`（`StateFlow<AppLanguage>`）读取；`res/values/strings.xml` 与 `res/values-en/strings.xml` 只保留 `app_name`；语言选择持久化、杀进程保留。`I18nCompletenessTest` 锁定 zh/en 字段与参数化键集合一致，并扫描 main 源码确认除 `FocusStrings` 与 `res/` 外无遗漏用户可见中文字面量（注释允许）。
- **静态门禁**：`node tools/spatial-lint/cli.mjs --strict .` 0 error；grep 门禁无 `#000`/深灰实色描边、无 emoji 图标；`scripts/check-ip-gate.sh`（对标产品名与第三方 IP 词在 `app/` 与仓根物料 0 命中，`docs/` 对比文档白名单）、`scripts/zero-leak-audit.sh`（无序列号/内网 IP/密钥/个人信息）、`scripts/verify-licenses.sh`（依赖许可扫描无 GPL/LGPL/AGPL）全部通过。

## 10. 明确不做（v1.0 参赛版范围外，不得留半成品入口）

- 账号、登录、云同步、多设备、排行榜、社交分享卡片、UGC 内容流。
- 在线音频/流媒体、自定义音轨导入（v1.1 可经 SAF/GazeDrop 接收用户自有音轨）、呼吸课程、引导语音/TTS、冥想内容库。
- Full Space `Stage` 与 3D 木鱼模型 / 空间锚定（MVP 全部为 Planar 窗内 Compose Canvas 2D；Core ECS 3D 路径赛后验证）。
- 眼动追踪专属交互与 `EYE_TRACKING`/`HAND_TRACKING`/`SPATIAL_DATA` 运行时权限；dwell 驻留确认模式；不做手部关节自研手势。
- 系统通知与后台前台服务保活（计时基于时间戳，进程存活期间准确；摘头显/切后台后的通知与 AlarmManager 提醒列二期）。
- 多人自习室/房间码、健康平台（心率/睡眠）接入、付费内容包与内购、广告。
- 中文/英文以外语种、手机/平板 2D 版、数据导出文件、桌面小组件。
- 与云息之间 MVP 不做 Intent 跳转或构建依赖（v1.1 可评估「在云息中做完整练习」深链，目标包未安装则隐藏）；不抽共享呼吸库（赛后出现第三个呼吸使用者或两产品需同步演进时，再抽独立 `space-breath-core` MIT 库）。

## 11. 验收清单

### 11.1 构建与自动化门禁（本机 JDK21 离线）

```sh
JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew --offline assembleDebug testDebugUnitTest
# 另需：./gradlew assembleRelease assembleDebugAndroidTest 全绿；
# python3 -I tools/vibelab_check.py 无 FAIL；
# node tools/spatial-lint/cli.mjs --strict . 0 error；
# scripts/check-ip-gate.sh && scripts/zero-leak-audit.sh && scripts/verify-licenses.sh
```

云端 Vibe Lab 用 JDK 17（`$HOME/.local/share/mise/installs/java/temurin-17`）跑 `./gradlew --offline assembleRelease`；依赖只走公开 Maven 与 PICO Volcengine 仓库，无 `mavenLocal()`；`.gitignore` 排除 `*.aar`、`build/`、`.gradle/`、`local.properties`、keystore，不提交 PICO SDK 二进制。

### 11.2 功能验收（逐项可演示）

- [ ] 新仓基线：MIT LICENSE、README、`PRIVACY.md`、`THIRD_PARTY_NOTICES.md`、`ASSET_CREDITS.md`、`vibelab.yaml`、校验器、spatial-lint、R1001 三层图标齐备；Space Pro 可安装/启动/退出/恢复；冷启动到主面板可交互 ≤3 s。
- [ ] 单一 `FocusController` 持有全部计时/计数/设置状态；W1/W2/设置/胶囊收集同一实例，任一表面操作后其余表面同次重组更新；代码中不存在第二个持有计时/计数状态的 Composable 或单例。
- [ ] 番茄引擎：25:00 自然完成、暂停冻结、恢复续算、模拟后台 10 分钟大 tick 不丢时间、轮次 1→4→长休切换、自定义值 clamp，单测全过。
- [ ] 计时呈现：`mm:ss` 与环进度为引擎时间纯函数；阶段切换时文字/轻铃/触觉/环四者一致；暂停后环与数字冻结不跳变。
- [ ] 会话落账：自然完成写 `completed=true`；≥60 s 提前结束计分钟；<60 s 只留记录；force-stop 后记录不丢；原子写 / `.bak` / 损坏隔离单测通过。
- [ ] 声景：5 通道同时播放、独立音量、叠加无爆音、循环无明显接缝、800 ms 淡入淡出；30 分钟 soak 后 MediaPlayer 实例与文件句柄不泄漏；`ASSET_CREDITS.md` 与文件一一对应且许可全部 CC0-1.0 或自有 MIT。
- [ ] 木鱼：眼手路径连敲 50 次，计数/combo/音效/触觉/光效每次一致、无漏计重计；快速连敲 20 次 SoundPool 不丢拍、不爆音、流不耗尽；三音色切换持久化；杀进程后当日敲击数保留；手柄与键盘路径结果相同。
- [ ] 统计 W2：完成一个专注块后四数字、柱图、月历格、列表同次刷新；翻月正确；streak 跨月 / 今天无记录从昨天起算 / 断签用例全过；W2 开关 30 次窗口与 Activity 数恒定。
- [ ] 呼吸：vendored 内核及其测试在新仓全绿；三模式毫秒常量与云息逐值一致（box 4000×4；478 4000/7000/8000；resonant 5500/5400）；相位环/文字/轻铃正确且不改变番茄倒计时；关闭呼吸时休息流程与普通倒计时完全相同。
- [ ] 多窗与返回：W1+W2 同屏可见可操作；Esc/手柄 B 按优先级逐层关闭（W2 → 设置 → 确认卡 → 完成面板 → READY → 退出）。
- [ ] 三通道等价：纯键盘全流程（1 分钟自定义 → 开始 → `K`×10 → 暂停 → 结束并记录 → `S` 开 W2）、纯裸手眼手、纯手柄路径各完整走一遍。
- [ ] 双语：切换后全 UI（含 W2、设置、错误文案）即时变语言且杀进程保留；`I18nCompletenessTest` 通过。
- [ ] 无障碍：spatial-lint strict 0 error；无黑/深灰实色描边、无 emoji 图标；可点区域 ≥60 dp；大字号无截断；降低透明度实底、大字号、减少动效均生效；文字对比 ≥4.5:1 有色值审查与真机走查记录。
- [ ] 离线与权限：**飞行模式下完成配置→计时→声景→木鱼→统计→设置全流程（无网络可用）**；Manifest 无 `INTERNET` 与任何 `uses-permission`；`dumpsys package` 权限/特性列表与 §7 一致；源码网络门禁通过。

### 11.3 测试覆盖

JVM 单测（`testDebugUnitTest`）：`PomodoroEngineTest`（假时钟）、`BreathPatternsTest`/`BreathTimelineTest`（vendored 快照常量与任意 `plannedMs`）、`FocusCodecTest`（JSON 往返/缺字段默认/坏 JSON）、`FocusLogStoreTest`（临时目录原子写/`.bak` 恢复/主备皆坏隔离/300 ms 合并）、`FocusStatsTest`（分钟与番茄口径、streak 三情形、7 日键、月历五档、20 条截断）、`FishStatsTest`（跨日聚合、combo 2000 ms 超时、bestCombo、假时钟 50 连敲序列）、`I18nCompletenessTest`、`AudioGeneratorReproTest`（固定种子再生成 WAV 与入库产物一致、木鱼 <60 KB、噪声首尾样本差在阈值内）。仪器测试（`assembleDebugAndroidTest`，QuietTestRunner 不启空间窗口）：Manifest 断言（无 INTERNET/权限、meta、LAUNCHER、configChanges、singleTask）、真实 `filesDir` 存储与设置默认值、5 ogg + 5 wav 资产可经 MediaPlayer/SoundPool 加载。窗口 DSL 与眼手捏合不做仪器自动化，列入真机手工矩阵。

### 11.4 性能预算与 30 分钟 Soak（提交硬门禁）

预算（设备基线：Space Pro SM8850P，90 Hz，Shared Space `MemAvailable` 约 4.25 GB）：90 Hz 下 W1/W2 交互稳态 App 帧 ≥80 fps；木鱼连敲与滑块拖拽段 `gfxinfo` 90 百分位帧 ≤11.1 ms、Janky frames <5%；Canvas 每帧 App 侧绘制 ≤6 ms，主线程零文件 IO、零音频解码；APK ≤40 MB（5 条 CC0 ogg 约 1.27 MiB + 合成 WAV 约 1 MiB + 矢量/图标）；运行 PSS 稳态 ≤350 MB（红线 500 MB），soak 第 5 分钟后稳态、末 10 分钟均值相对第 5–10 分钟增长 <20% 且无单调线性泄漏；冷启动 ≤3 s；应用私有数据 ≤10 MB；`dumpsys thermalservice` 无 `THROTTLING/SEVERE/CRITICAL`、各 thermal zone 温度末段趋平；W2 开关 30 次窗口数恒定、音频 fd/实例数不增长；APK 通过 `zipalign -c -P 16`、仅 arm64-v8a。

**30 分钟连续运行方案（Space Pro 真机，用户本人执行 adb 与佩戴；Agent 不运行 adb）**：至少 6 轮业务循环共 30 分钟——① 冷启动记 TotalTime 并核对默认值；② 配置轮（50/10、1 分钟自定义、拖全部音量、轮次 2/4/6、中→EN→中、实底/大字号/减动效各一次）；③ 计时轮（60–90 s 运行、暂停冻结核对、继续、1 分钟自然完成核对四者一致与落账/W2 刷新，再制造 ≥60 s 与 <60 s 两次提前结束）；④ 轮次呼吸轮（1 分钟专注 + 1 分钟休息、轮次 2 验证长休触发，呼吸依次切三模式并核对常量）；⑤ 木鱼压力轮（5 组×10 连敲组间停 3 s、三音色各 10 次、缩放各 2 次）；⑥ 声景压力轮（5 通道全开不同音量混音 ≥5 分钟、逐通道开关 2 轮、系统音频抢占一次）；⑦ 多窗轮（W2 核对、开关累计 ≥30 次、翻月 3 次、设置开关与 Esc 优先级）；⑧ 持久化演练 ≥2 次（`am force-stop` 后重启核对保留；debug 包经 run-as 制造主文件损坏验证 bak/隔离提示）。每 5 分钟采样 `dumpsys meminfo`（TOTAL PSS/RSS）、`dumpsys gfxinfo`（Total/Janky/90/95/99）、`dumpsys thermalservice` 与 thermal_zone 温度、`logcat`（FATAL EXCEPTION/ANR/MediaPlayer/SoundPool）。

**通过标准（全部满足才可提交）**：30 分钟 **0 崩溃、0 ANR、无卡死**（force-stop 演练外进程始终存活）；数据不丢；连敲 50 次无漏计/重计/丢音；5 通道混音无爆音、循环无明显接缝、句柄不泄漏；W2 开关 30 次窗口/Activity 数恒定；内存/帧率/热达预算；JSON 多次原子写后合法；全部 JVM 单测、静态门禁与三脚本通过；产出 `docs/soak-focusspace-<date>.md` 报告（设备序列号脱敏，不进公开仓）。另录 <3 分钟真实实录，前 15 秒固定为「注视木鱼捏合 → 光效触觉计数 → 番茄开始 → 多轨声景 → W2 联动」。

### 11.5 物料与提交

MIT LICENSE、README（构建/离线命令/安装/三通道操作/测试/第三方许可/PICO SDK 前置说明）、`PRIVACY.md`、`THIRD_PARTY_NOTICES.md`、`ASSET_CREDITS.md`、`vibelab.yaml` 真实字段（`app.name`「FocusSpace 专注舱」≤50 字符、slogan ≤80、description ≤1000 且首行赛事前缀、`build.repo_url` 与 public、`tech_stack: android_spatial`、containers 含 `MainPlanarWindow` 与 `focus_stats`、features 只勾 `controller_support` 不勾 hand/eye tracking）；R1001 三层 1024 图标 + SDF meta、1024² 方海报、2560×1440 宽海报（标题高 ≥ 画面 6%）与 ≥1 张 2560×1440 真机详情图、<3 分钟真实实录；图片 sRGB、去 EXIF、体积达标。提交前锁定 40 位 Commit SHA 填入赛事表单与 yaml、存档 APK SHA-256；**adb 安装/真机操作、git push 与 Vibe Lab/赛事提交由用户本人完成；本阶段只写文档并提交文档，不 push**。

## 12. 复用、许可与里程碑

- **云息呼吸内核：复制冻结快照（vendoring），不抽共享库、不做构建依赖**。从 `cloudbreath-xr` 的 `app/src/main/kotlin/io/github/boulea7/cloudbreath/core/` 复制 `BreathPatterns.kt`、`BreathTimeline.kt`、`BreathMotion.kt`、`Clock.kt`（含 `CloudbreathTime`）到本仓 `breath/`，包名改为 `io.github.boulea7.focusspace.breath`、类名保留、逻辑不改；复制 `BreathTimelineTest`/`BreathPatternsTest` 随仓跑绿；另复制 `spatial/SpatialHapticFeedback.kt`、`spatial/SpatialAudioCuePlayer.kt`。每个文件头加 `// FOCUSSPACE-VENDOR: from cloudbreath-xr @ <commit-sha> (MIT, Copyright (c) 2026 Boulea7); package relocated; no logic changes`；**Day1 记录云息快照来源 commit SHA** 到 `THIRD_PARTY_NOTICES.md` 与本仓台账并附 MIT 全文。不复制云息的 `BreathSession`/`CheckIn`/`Journal*`/`CloudbreathCalendar`/设置/全部 UI 与 `AmbientMixer`。
- **许可台账**：产品代码与原创素材 MIT（Copyright (c) 2026 Boulea7）；5 条 CC0 音频为公共领域贡献并逐条登记；PICO Spatial SDK 6.3.4 为专有 EULA 平台依赖，Gradle 从 `https://artifact.bytedance.com/repository/Volcengine` 拉 AAR，仓内不提交/不再分发 SDK 二进制，README 写明需 PICO 开发者账号并接受协议；依赖面与云息基线对齐（Kotlin 2.1.20、AndroidX core-ktx 1.13.0 / appcompat 1.6.1 / annotation 1.7.0、JUnit 4.13.2 仅测试、org.json 20240303 仅测试）；不引入 Media3/Room/DataStore/Coil/Glide/OkHttp/Retrofit/Oboe 与任何 copyleft 依赖；`tools/spatial-lint` 与 `tools/vibelab_check.py` 从矩阵仓复制并保留其许可/文件头。
- **里程碑（对齐 2026-12-19 提交）**：Day1（12-05）仓壳改名 + vendoring 内核与测试全绿 + 校验器无 FAIL；Day2 领域层（引擎/存储/统计）与单测；Day3 Controller/StateFlow/tick/IO、FocusTokens、中英 i18n、W1 骨架；Day4 计时环与开始/暂停/完成/确认卡联调、阶段音触觉落账；Day5 CC0 资产台账 + 音频生成脚本 + 五通道混音器；Day6 木鱼合成与 Canvas 交互 + 缩放手势真机 spike 回写；Day7 W2 统计窗与固定 id 多窗；Day8 呼吸集成 + 设置 Subwindow + lint strict + 中英截图；Day9（12-13）Space Pro 真机第一轮三通道/音频/多窗/权限/性能采样；Day10（12-14）30 分钟 soak 与报告、release APK 校验、文档定稿、锁定候选 Commit；12-15–16 回归缓冲与物料；12-17 物料与 yaml 冻结；12-18 模拟提审；12-19 09:00 前由用户本人提交。
