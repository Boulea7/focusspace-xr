# 专注舱 FocusSpace · 路演工具包（ROADSHOW KIT）

> 适用：PICO Space Program / Vibe Lab 现场路演与评委体验。
> 事实口径：本文描述的每一个功能都对应仓库当前代码（路径均为仓库相对路径）；
> 所有输入路径（注视捏合 / 手柄 / 键盘 / 返回键）均已在源码中逐处核对。
> `store/screens/real-*.png` 是应用自身 Compose UI 在 JVM 上的真实渲染帧，
> 不是头显真机截图；头显真机 30 分钟 soak 与实拍由维护者按
> [`SOAK_CHECKLIST.md`](SOAK_CHECKLIST.md)（含每 5 分钟采样表与通过判据；
> 早期协议另见 [`SPEC.md`](SPEC.md) §11.4）在 Space Pro 上执行
> （仓库当前不含真机验收记录）。仓库另含固定种子的纯 JVM 45 模拟分钟
> soak 仿真 `SoakSimulationTest`，结果与覆盖边界见 `SOAK_CHECKLIST.md` §4。
> 本文不引用任何第三方 IP 名称，不包含内网地址、设备序列号或个人数据。

---

## 1. 三分钟故事板（0:00–3:00）

建议主讲人佩戴头显、投屏到评委屏幕；另一位同伴负责递手柄 / 键盘兜底。
全程只操作一台 Space Pro，应用保持在 W1 主台。

| 时间 | 段落 | 主讲人动作 | 评委应看到 | 代码 / 物料依据 |
| --- | --- | --- | --- | --- |
| 0:00–0:20 | **钩子** | 戴上头显，镜头先给 W1 首屏双栏：左侧蓝色计时环 + 番茄配置，右侧原创暖木木鱼 | 白色液态玻璃空间主台，计时环与木鱼同框；底部常驻「开始专注」 | `ui/FocusDesk.kt`（`FocusDeskContent` 双栏）、`ui/TimerRing.kt`、`ui/WoodfishPad.kt`；帧 `store/screens/real-desk-overview-zh.png` |
| 0:20–0:40 | **问题** | 口述：手机番茄 App 是平面列表，专注时仍被通知和社交入口包围；VR 里常见作品是视频贴图或「动不了、进不去」 | 画面停在 W1，手指向 60 dp 大控件与注视高亮提示 | `docs/SPEC.md` 市场与差异化章节；`tokens/FocusTokens.kt`（`HitMin=60.dp`） |
| 0:40–1:05 | **现场演示①：启动番茄** | 注视底部「开始专注」CTA，待高亮后捏合（或按 `Space`） | 计时环变蓝并开始倒数（演示编排用 1 分钟自定义块，显示 `01:00`），状态变「专注中」「第 1 / 4 轮」，CTA 变「暂停 / 结束」；配置行锁定为「进行中锁定」 | `state/FocusController.kt`（`startFocus/pauseFocus/resumeFocus`）、`core/PomodoroEngine.kt`、`ui/FocusDesk.kt`（`primaryAction`、`BottomControlBar`、`LockedConfigSummary`） |
| 1:05–1:35 | **现场演示②：电子木鱼** | 注视木鱼连续捏合 6–8 次（兜底按 `K`）；第 5 次起停顿半秒再连敲 | 每次敲击：合成木鱼声、180 ms 回弹、金色光环 + 7 粒粒子、短触觉；「今日 N 击」递增，2 秒内连击显示「连击 x2…x5」（x5 为金色增强徽章）；再点「木鱼音效」开关静音后继续敲——计数与连击照常 | `ui/WoodfishPad.kt`（敲击反馈、`bursts` 上限 14）、`core/FishStats.kt`（2 秒连击窗口）、`audio/WoodfishPlayer.kt`（SoundPool 16 流、三音色）、`spatial/SpatialHapticFeedback.kt` |
| 1:35–1:55 | **现场演示③：五轨声景** | 在右栏声景卡打开「雨」「林鸟」，拖动雨音量到约 60%；快速连点一次开关 | 两条轨道开关变蓝、音量条即时变化；800 ms 淡入，雨声 / 鸟鸣可闻且可与木鱼叠加；五轨（雨 / 林鸟 / 风 / 白噪 / 棕噪）独立 | `ui/SoundscapePanel.kt`、`audio/SoundscapeMixer.kt`（5 个复用 MediaPlayer、800 ms 淡变、竞态代际保护）、`core/FocusModels.kt`（`SoundChannel`） |
| 1:55–2:15 | **现场演示④：完成闭环与呼吸** | 保持操作到 1 分钟块自然结束（若已按 §2 预开呼吸默认，休息自动开始）；指呼吸环；点「跳过休息」 | 到点出现完成面板 + 轻铃 + 成功触觉；自动进入短休，呼吸环走方块 4-4-4-4（「吸气 2」相位），相位切换有轻铃；「跳过休息」后回到「准备开始」，轮次推进 | `core/PomodoroEngine.kt`（自然完成自动开休息、级联）、`breath/BreathTimeline.kt`、`state/FocusController.kt`（`handleEngineEvents`、`detectBreathPhaseCue`）、`ui/FocusDesk.kt`（`CompletionOverlay`、呼吸段）、帧 `store/screens/real-break-breath-zh.png` |
| 2:15–2:40 | **空间特性：多窗口 / 双语 / 设置** | 点顶栏「统计」（或按 `S`）打开 W2；翻月一次；点「关闭窗口」（或 `Esc`）。点底部胶囊「EN」切英文，再点「中」切回。点齿轮（或 `G`）打开设置 Subwindow，展示音色 / 缩放 / 无障碍开关后 `Esc` 关闭 | W2 独立窗口出现：四大数字、近 7 日柱状图、可翻月历、最近 20 条；语言切换即时、全 UI 文案跟随（`Focusing / Round 1 / 4`）；设置面板含语言、大字号 / 降低透明度 / 减少动效、触觉 / 提示音、木鱼音色与缩放、呼吸模式、清空统计 | `Main.kt`（W1 `MainPlanarWindow` + W2 `focus_stats` `WindowContainer`）、`ui/StatsWindow.kt`、`ui/StatsCharts.kt`、`ui/SettingsSubwindow.kt`、`i18n/FocusStrings.kt`、`platform/LaunchActivity.kt`（OnBackInvoked） |
| 2:40–2:52 | **开源与工程** | 切到仓库页 / 投屏 README：MIT 许可、零权限、离线、测试与物料管线 | 展示 `LICENSE`、`PRIVACY.md`、`ASSET_CREDITS.md`、`THIRD_PARTY_NOTICES.md`、`app/src/test/`（31 个测试类、173 个用例，含固定种子 45 模拟分钟 soak 仿真）、`tools/` 物料脚本；说明 JVM 真实渲染帧与原子落盘测试 | `README.md`、`LICENSE`、`PRIVACY.md`、`tools/vibelab_check.py`、`app/src/test/kotlin/`（核心状态机 / 持久化 / i18n / 权限门禁 / Compose 渲染 / soak） |
| 2:52–3:00 | **收尾** | 回到 W1，一句收束：「专注舱把番茄钟、声景和木鱼做成一扇真正的空间窗口；完全离线、开源、可验证。」 | 画面停在 W1 双栏首屏；鞠躬 / 进入问答 | 海报 `store/poster-2560x1440.jpg`、详情图 `store/detail-1.jpg`…`detail-7.jpg` |

> 时间弹性：若现场等待 1 分钟块完成有压力，可把演示④改为「结束」→ 确认卡「结束并记录」的提前结束闭环（见 §2 步骤 S7b），同样落账并在 W2 出现记录；自然完成 + 呼吸是最强闭环，建议彩排时计时。

---

## 2. 头显演示 Runbook（按顺序操作）

### 2.1 演示前准备（评委入场前完成，不计入 3 分钟）

1. **安装与启动**（由维护者本人执行；自动化流程不操作 adb）：
   ```sh
   cd ~/Developer/Personal/focusspace-xr
   adb devices                      # 确认 Space Pro 在线
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
   也可使用 `./gradlew assembleRelease -Pvibelab.localDebugSigning=true` 后安装
   `app/build/outputs/apk/release/app-release.apk`（见 `README.md`「安装到 Space Pro」）。
2. **数据编排（二选一）**：
   - **完整闭环版（推荐）**：首次启动后在 W1 左栏番茄配置点「自定义」，把专注时长设为 **1 分钟**、短休 **1 分钟**（滑块或聚焦后方向键 ±1，Shift ±5）；进入顶栏齿轮 →「呼吸」分区打开「休息呼吸引导」默认开关、模式保持「方块 4-4-4-4」。这样 3 分钟内可以现场走完「专注 → 自然完成 → 休息呼吸」。
   - **数据丰满版**：演示前先完整跑完一个 1 分钟块并打开一次 W2，使今日四大数字与月历有真实记录；注意 W2 里的数字来自本机真实记录，与 `store/screens/` 中带样例数据的 JVM 渲染帧不同，这一点问答时主动说明。
3. **音频与佩戴**：把头显媒体音量调到可闻；确认木鱼卡「木鱼音效」开关为开（默认开、持久化）；声景「雨」默认开启且音量 40%。戴好头显、调好瞳距，确认手柄电量；如有物理键盘可提前配对（Android 蓝牙键盘即可，应用处理标准 `KeyEvent`）。
4. **彩排一遍输入链**：注视 W1 底部 CTA 应出现高亮（`spatialHoverEffect`），捏合可激活；注视木鱼出现高亮、捏合敲击有反馈。若注视 / 捏合不稳定，直接按 §2.4 降级。
5. **物料备用**：投屏设备打开仓库 README 与 `store/` 海报 / 详情图，供开源段与问答展示。

### 2.2 正式步骤与预期画面

| 步骤 | 操作（主路径：眼动 + 捏合） | 评委应看到 | 等价输入（代码已核对） |
| --- | --- | --- | --- |
| S1 启动应用 | 头显应用列表点「专注舱」 | W1 `MainPlanarWindow`（清单默认 1120×720 dp）白色液态玻璃主台：顶栏「FocusSpace 专注舱 / 统计 / EN / 设置」；左栏计时环 + 番茄配置；右栏木鱼卡；底部主 CTA | 应用图标点击由 PICO 启动器处理 |
| S2 认识首屏 | 视线缓慢扫过各卡片 | 控件悬停高亮；所有可点件 ≥60 dp 命中区、相邻间距 ≥16 dp；无裁切、无重叠 | 手柄射线指向控件同样高亮 |
| S3 开始专注 | 注视底部 CTA「开始专注」，高亮后捏合 | 环变蓝、数字从 `01:00`（编排版）或 `25:00`（默认版）开始倒数；状态「专注中」、「第 1 / 4 轮」；CTA 变为「暂停」+「结束」；配置区显示「进行中锁定」 | 键盘 `Space` / `Enter`（根级 `onKeyEvent`，忽略长按重复）；手柄射线 + 扳机点击同一 CTA |
| S4 暂停 / 继续（可选，约 5 秒） | 捏合「暂停」，再捏合「继续」 | 暂停时环与数字冻结（显示「已暂停」），声景淡出暂停并保留位置；继续后按冻结剩余重建截止时间，环无缝接续，声景淡入恢复 | `Space` 在暂停 / 继续间切换；代码：`FocusController.pauseFocus/resumeFocus` |
| S5 敲木鱼 | 注视木鱼本体，捏合 6–8 次，节奏约每秒 1 次；第 5 次后稍停 | 每次：木鱼声（三音色之一，默认「清亮」）、鱼身 180 ms 回弹、金色光环与粒子、右手柄短触觉（18 ms / 180 Hz）；「今日 N 击」递增；2 秒窗口内连击徽章 `连击 x2…x5`，x5 为金色增强 | 键盘 `K`（可连按，长按重复被忽略）；手柄射线对准木鱼扣扳机（木鱼与按钮共用 `clickable`） |
| S6 静音开关 | 捏合木鱼卡上「木鱼音效」Switch 关闭，再敲 2 次；然后重新打开 | 开关态即时变化并持久化；静音后敲击仍有回弹 / 金光 / 触觉 / 计数 / 连击；重开后声音恢复 | 键盘无直接绑定；可在设置 Subwindow「电子木鱼」分区同一开关操作；代码：`FocusController.setWoodfishSoundEnabled` |
| S7 声景混音 | 右栏声景卡依次打开「雨」「林鸟」，拖动「雨」音量滑块到约 60%；可再开「风 / 白噪 / 棕噪」 | 开关与音量条即时响应；800 ms 淡入；多轨叠加；快速连点开关不会丢声道或留静音（淡变有代际保护） | 滑块聚焦后 `←/→` 微调 ±0.05、`Shift+←/→` ±0.10（`FocusSlider` 的 `onKeyEvent`）；手柄射线拖拽 |
| S8 完成闭环（编排版） | 保持演示直到 1 分钟块到点（期间可继续 S5/S7） | 到点瞬间：完成面板（含本次时长）、完成轻铃、成功触觉；引擎自动开 1 分钟短休，倒计时 `01:00` 起；若已开呼吸默认，出现呼吸环与「吸气 / 呼气」相位文字，相位切换轻铃 | 无需操作；后台大时间跳变也由引擎级联补算，不会吃掉休息时间 |
| S8b 提前结束（标准版替代） | 捏合底部「结束」→ 确认卡「结束本次专注？」→「结束并记录」 | 确认卡弹出（此时根级 Space/Enter/S/G 让位给弹层）；确认后记录一条「提前结束」（≥60 秒仍计入分钟 / 打卡），回到「准备开始」 | 键盘 `Esc` 打开结束确认；确认卡按钮可用 `Enter`；代码：`requestEndConfirm/confirmEndEarly` |
| S9 呼吸与跳过 | 看呼吸环 2–3 个相位；捏合「跳过休息」 | 方块 4-4-4-4 相位环与相位文字；跳过後休息记录落账（标记「已跳过」），回到 READY，轮次 +1 | `Esc` 不走跳过（Esc 在休息中走返回链）；跳过按钮为普通 `clickable` / 手柄扳机 |
| S10 W2 统计窗口 | 捏合顶栏「统计」按钮 | 独立 W2 窗口（id `focus_stats`，720×820 dp）打开：四大数字（今日分钟 / 番茄 / 连续天数 / 木鱼）、近 7 日柱状图、当月六行月历（今日高亮）、最近 20 条记录；与 W1 同一 `FocusController` StateFlow，数据一致 | 键盘 `S`（无模态时）；手柄射线点「统计」 |
| S11 翻月与关闭 W2 | 捏合月历 `‹` 翻到上月再 `›` 回当月；捏合「关闭窗口」 | 月历切换并重算 42 格；不可翻到当前月之后；关闭后 W2 窗口消失，`statsOpen` 复位 | W2 内 `Esc` 或手柄 `B` 经 `FocusController.handleBack()` 关闭 W2（优先链第 1 级）；W2 根节点也有自己的 Esc 处理 |
| S12 双语与设置 | 点底部 Augment 胶囊上的「EN」；观察全 UI；再点「中」。点顶栏齿轮打开设置 Subwindow，展示「语言 / 显示与无障碍（大字号、降低透明度、减少动效）/ 反馈（触觉、提示音音量）/ 电子木鱼（三音色、缩放滑块）/ 呼吸（默认开关、三模式）/ 清空全部统计」；按 `Esc` 关闭 | 英文态：`Focusing / Round 1 / 4 / N taps today / Combo xN / Wooden fish sound / Pause / End` 等完整翻译，栏序几何不变；设置改动即时生效并写 SharedPreferences；`Esc` 逐层关闭 Subwindow | 键盘 `G` 开设置、`Esc` 关；`[` / `]` 全局缩放木鱼 0.05 步进（0.8–1.4 钳制）；设置内语言分段可手柄 / 键盘操作 |

### 2.3 临场异常处理

- **注视没有高亮 / 捏合无响应**：先重新佩戴、确认视线落在控件中心（热区 ≥60 dp）；仍失败立即切换**手柄射线 + 扳机**（所有演示控件都是标准 Compose `clickable`，手柄射线走同一点击链）。
- **手柄也不可用**：使用已配对物理键盘，按 §2.4 键位表完成全部主流程；键盘处理器在代码中与眼手路径调用同一批 `FocusController` 意图，结果完全一致。
- **听不到声音**：依次检查头显媒体音量、木鱼卡 / 设置里的「木鱼音效」开关、声景轨道开关与音量；音频播放全部 `runCatching` 兜底，音频失败不影响计时、计数、连击与触觉。
- **输入连击异常**：键盘处理器显式忽略 `repeatCount != 0` 的长按重复；演示时用短促点按。
- **弹层挡住快捷键**：结束确认卡、完成面板、设置 Subwindow、清空统计确认打开时，根级 `Space/Enter/S/G` 自动停用并把按键链交给最上层弹层；`Esc` 始终走 `handleBack()` 七级优先级链。
- **W2 打不开**：用 `S` 或顶栏「统计」；若窗口曾被拖到视野外，`Esc`/`B` 先关闭再重新打开（固定 id 单例）。

### 2.4 已核对的键盘 / 手柄映射（源码事实）

| 操作 | 眼动 / 手柄主路径 | 物理键盘（代码位置） |
| --- | --- | --- |
| 开始 / 暂停 / 继续 | 底部主 CTA `clickable` → `primaryAction` | `Space` / `Enter`（`ui/FocusDesk.kt` 根 `onKeyEvent`，忽略长按重复；模态打开时不触发） |
| 敲击木鱼 | 木鱼 `spatialHoverEffect()` + `clickable { controller.tapWoodfish() }` | `K`（同上处理器） |
| 打开 W2 统计 | 顶栏「统计」→ `openWindowContainer("focus_stats")` | `S`（无模态时） |
| 打开设置 | 顶栏齿轮 → `controller.openSettings()` | `G`（无模态时） |
| 返回 / 关闭弹层 / 关 W2 | 手柄 `B`、系统返回 → `OnBackInvokedCallback` / `onBackPressed` → `FocusController.handleBack()` | `Esc`（W1 根处理器与 W2 根处理器均接线） |
| 木鱼缩放 | 缩放行 A−/A+、滑块、双指 `detectTransformGestures` | `[` / `]`（±0.05）；滑块聚焦后方向键 ±step、`Shift` 大步进（`ui/FocusComponents.kt` `FocusSlider`） |
| 滑块微调 | 射线 / 拖拽 | `DPAD_LEFT/RIGHT/UP/DOWN` |

手柄 `B` 映射为系统返回事件是 PICO OS 的标准行为，应用侧在
`platform/LaunchActivity.kt` 同时注册 Android 13+ `OnBackInvokedCallback`
与 API 32 的 `onBackPressed`，两条路径都进入同一个 `handleBack()` 优先级链。

---

## 3. 官方评分项 → 功能与代码映射

评分权重按赛题：创新 25 / 界面视觉 15 / 交互体验 15（含多窗口）/ 功能设计 25 /
完成度 10 / 路演 10。

| 评分维度（分值） | 具体得分点 | 仓库实现位置 | 现场 / 证据 |
| --- | --- | --- | --- |
| **创新（25）** | 为空间计算重新设计的信息架构，而非手机 UI 拉伸 | `Main.kt`（W1 `MainPlanarWindow` 1120×720 + W2 `focus_stats` `WindowContainer` 720×820 + 设置 `Subwindow` + 底部 `Augment` 胶囊）；`ui/FocusDesk.kt` | §2 S10/S12 多表面同屏 |
| **创新（25）** | 把原创电子木鱼做成 W1 最大可交互主件：程序绘制造型 + 合成音色 + 光效粒子 + 触觉 + 连击 | `ui/WoodfishPad.kt`（`drawWoodfishBody` 纯 Canvas 原创绘制、`drawFishEffects`）、`audio/WoodfishPlayer.kt`、`tools/gen_woodfish.py`、`store/source/` | §2 S5；`store/detail-1.jpg` |
| **创新（25）** | 眼动 / 手柄 / 键盘三通道等价，同一控制器意图 | `ui/FocusDesk.kt` `onKeyEvent`、`WoodfishPad.kt` `clickable/pointerInput`、`state/FocusController.kt` | §2.4 映射表；兜底演示 |
| **创新（25）** | 复用自有纯 Kotlin 呼吸领域内核（快照复制、无构建依赖、逻辑不变） | `breath/BreathTimeline.kt`、`BreathPatterns.kt`、`BreathMotion.kt`、`THIRD_PARTY_NOTICES.md` | §2 S8；`breath/*Test.kt` |
| **界面视觉（15）** | 白色液态玻璃设计令牌体系、统一圆角 / 间距 / 色彩 / 字号 | `tokens/FocusTokens.kt`（唯一令牌）、`ui/FocusTheme.kt`、`tokens/` 玻璃修饰符 | 首屏双栏；`store/screens/real-*.png` 11 帧 |
| **界面视觉（15）** | 原创暖木木鱼美术与原创品牌图标 / 海报管线，无现成品牌素材 | `tools/make_woodfish_source.py`、`tools/make_icon.py`、`tools/make_poster.py`、`ASSET_CREDITS.md` | `store/icon-1024.jpg`、`poster-2560x1440.jpg`、`detail-1..7.jpg` |
| **界面视觉（15）** | 中英双语完整、几何在两种语言下一致 | `i18n/FocusStrings.kt`（ZH/EN 数据类）、`app/src/test/.../i18n/I18nCompletenessTest.kt` | §2 S12 即时切换 |
| **交互体验（15，含多窗口）** | 多窗口共享单一 StateFlow，无第二份计时 / 计数状态 | `state/FocusController.kt`（单一 `MutableStateFlow`、200 ms 节拍）、`state/FocusUiState.kt`、`Main.kt` | W1 与 W2 数字实时一致 |
| **交互体验（15，含多窗口）** | 人体工学：60 dp 热区、≥16 dp 间距、标准焦点 / 语义、滑块 ≥60 dp | `tokens/FocusTokens.kt`（`HitMin`、`GapMin`、`ButtonMinHeight`、`SliderMinHeight`、`Modifier.focusHitTarget`） | 注视高亮 + 捏合 |
| **交互体验（15，含多窗口）** | 完整返回栈优先级（W2 → 清空确认 → 设置 → 结束确认 → 完成面板 → 运行中结束确认 → 根退出） | `FocusController.handleBack()`、`platform/LaunchActivity.kt` | §2 S11/S12 逐层 Esc/B |
| **交互体验（15，含多窗口）** | 无障碍档位：1.15× 大字号、降低透明度实底高对比、减少动效；零悬停震动 | `FocusSettings`（`textScale/reduceTransparency/reduceMotion`）、`spatial/SpatialHapticFeedback.kt`（`ZeroHoverBuzzHapticConfiguration`） | 设置面板现场切换 |
| **功能设计（25）** | 番茄钟完整状态机：25/5、50/10、1–120 自定义；短休 1–30、长休 5–60；2/4/6 轮长休；暂停冻结、后台不丢、级联补算；提前结束防刷 | `core/PomodoroEngine.kt`、`core/FocusRules.kt`、`core/FocusModels.kt`；`PomodoroEngineTest.kt`（16 用例） | §2 S3/S4/S8/S8b |
| **功能设计（25）** | 五轨声景混音：独立开关 / 音量、800 ms 淡变、音频焦点三态处理、快速开关竞态保护、5 个 MediaPlayer 复用 | `audio/SoundscapeMixer.kt`、`core/FocusModels.kt`（`SoundChannel`）、`AudioGeneratorReproTest.kt` | §2 S7 |
| **功能设计（25）** | 木鱼计数 + 2 秒连击 + 三音色 + 0.8–1.4 缩放 + 独立持久化静音 | `core/FishStats.kt`、`FocusController.kt`、`WoodfishPlayer.kt`、`FocusSettings.kt` | §2 S5/S6/S12 |
| **功能设计（25）** | W2 统计：四大数字、近 7 日图、42 格月历翻页、最近 20 条、连续天数口径（≥60 秒） | `core/FocusStats.kt`、`ui/StatsCharts.kt`、`StatsWindow.kt`；`FocusStatsTest.kt` | §2 S10/S11 |
| **功能设计（25）** | 持久化与恢复：原子 tmp→rename + `.bak` + 损坏隔离 + 高版本 schema 只读降级；设置 SharedPreferences + JSON 编解码 | `core/FocusLogStore.kt`、`FocusLogRepository.kt`、`FocusCodec.kt`、`FocusSettingsCodec.kt`、`data/FocusSettingsStore.kt`；`FocusLogStoreTest/FocusLogRepositoryTest/FocusCodecTest/FocusSettingsTest` | 杀进程保留（问答 Q2） |
| **完成度（10）** | 自动化质量门：JVM 单元测试全绿（31 个测试类、173 个用例，含 `SoakSimulationTest` 45 模拟分钟确定性 soak、`StatsSnapshotCacheTest`、`SoundscapeMixerLifecycleTest`、`CopyContractTest`、`FocusDeskChromeGateTest`）、Manifest 零权限门禁、i18n parity、音频字节复现、Compose 商店渲染测试 | `app/src/test/`、`ManifestGateTest.kt`、`.github/workflows/ci.yml`、`docs/SOAK_CHECKLIST.md` | `./gradlew --offline testDebugUnitTest assembleDebug` |
| **完成度（10）** | 上架物料与自检：图标 / 宽海报 / 方海报 / 7 张详情图尺寸体积合规；`vibelab.yaml` 清单；仓库校验器 FAIL 0 | `store/`、`vibelab.yaml`、`tools/vibelab_check.py`；最终校验 `python3 -I ~/Developer/Personal/vibelab-starter/tools/vibelab_check.py .` | 校验汇总 `PASS 27 · WARN 0 · FAIL 0`（基线） |
| **完成度（10）** | 文档与合规齐全：README、PRIVACY、SPEC、规则证据、素材台账、第三方许可、MIT LICENSE、本路演包、30 分钟 soak 清单 | `README.md`、`PRIVACY.md`、`docs/SPEC.md`、`docs/VIBELAB_RULES.md`、`ASSET_CREDITS.md`、`THIRD_PARTY_NOTICES.md`、`docs/ROADSHOW.md`、`docs/SOAK_CHECKLIST.md` | 评委可直接查仓库；真机 soak 协议见 `docs/SOAK_CHECKLIST.md` §2（另见 `docs/SPEC.md` §11.4） |
| **路演（10）** | 3 分钟可走完的真实闭环 + 逐步骤 runbook + 评分映射 + 诚实问答（本文件） | `docs/ROADSHOW.md` | 按 §1 分镜彩排 |

---

## 4. 八个高频评委问题与诚实回答

**Q1：这个应用在真实 PICO 头显上跑过 30 分钟吗？崩溃率如何？**
A：仓库的自动化证据是：31 个 JVM 测试类、173 个用例全绿，覆盖番茄状态机
边界、落盘并发 / 恢复 / 高版本降级、呼吸时序、中英 parity、Manifest 零权限
门禁、音频再生成字节比对、Roborazzi + Robolectric 的真实 Compose 渲染帧，
以及一个固定种子（20261204）的纯 JVM soak 仿真：`SoakSimulationTest` 用假时钟
驱动 45 个模拟分钟（2700 个秒级动作步 + 后台大跳变），包含会话开始 / 暂停 /
恢复 / 自然完成 / 提前结束 / 跳过休息、语言切换、10 次落盘重载往返与一次清空，
断言无异常、状态机不变量、周 7 格 / 月 42 格 / 最近 20 条 / 木鱼 burst 14 等
上限、计数非负不溢出、持久化往返相等；同种子两次回放字节一致，单场景约
0.12 秒。商店图片是 JVM 渲染帧，不是真机截图。真机 30 分钟 soak 协议
（每 5 分钟业务动作与 `dumpsys meminfo / gfxinfo / thermalservice` 采样、
0 崩溃 / 0 ANR、内存不单调爬升等通过判据、风险→代码位置表）已写在
`docs/SOAK_CHECKLIST.md`（早期协议另见 `docs/SPEC.md` §11.4），由维护者本人
在 Space Pro 上执行（自动化流程不操作正在使用的头显、不运行 adb）；仓库当前
没有真机验收记录，路演前会按该协议完成彩排与 soak 并回填数据。我们不把 JVM
结果冒充真机结论。

**Q2：应用要联网吗？数据存在哪里？会不会收集用户数据？**
A：完全离线。`AndroidManifest.xml` 不声明任何 `<uses-permission>`，并有
`ManifestGateTest` 锁定零权限；不包含任何网络库调用。设置只存
`SharedPreferences("focusspace_settings")`；统计只存应用私有目录
`filesDir/focusspace/focus-log.json`（原子写 + 备份 + 损坏隔离）；
`allowBackup=false`，卸载即清除，应用内可「清空全部统计」。无账号、无埋点、
无广告 SDK。详见 `PRIVACY.md`。

**Q3：木鱼和声音素材是现成的商业素材吗？**
A：不是。木鱼三种音色是仓库 `tools/gen_woodfish.py` 用固定种子脚本合成的 WAV，
由 `WoodfishPlayer` 的 SoundPool 播放；白噪 / 棕噪同样是固定种子合成；
雨 / 林鸟 / 风三条是 CC0 许可的 OGG，作者与来源逐条登记在
`ASSET_CREDITS.md`，许可全文在 `THIRD_PARTY_NOTICES.md`。木鱼造型、图标、
海报均由仓库 Python 脚本原创绘制（`tools/make_woodfish_source.py`、
`make_icon.py`、`make_poster.py`），不使用任何现有品牌素材或第三方 IP 形象。

**Q4：支持哪些设备？其他 VR 头显或手机能用吗？**
A：目标设备是 PICO Space Pro（PICO OS 6、PICO Spatial SDK 6.3.4 Spatial
Compose），`minSdk 32`、`targetSdk 35`、仅打包 `arm64-v8a`，原生库按 16 KB
页对齐。它依赖 PICO Spatial 的窗口容器、Subwindow、Augment 与手柄触觉 API，
没有在其他品牌头显或普通手机上适配 / 验证；JVM 渲染帧用于物料与回归，
不代表其他设备的真机表现。

**Q5：空间版和普通手机番茄 App 的本质区别是什么？**
A：三点。一是原生空间多窗口：W1 主台、可独立开关的 W2 统计窗、设置
Subwindow、底部 Augment 状态胶囊是四个真实空间表面，共享同一进程
`FocusController` 的单一 StateFlow，W1 操作即时反映到 W2。二是把木鱼做成
空间主交互件：注视捏合 / 手柄扳机 / 键盘三通道等价，带空间触觉与 Canvas
光效。三是为佩戴场景做的人体工学：60 dp 热区、16 dp 间距、零悬停震动、
大字号 / 高对比 / 减动效档位和全键盘映射，评委不戴稳、追踪抖动时也有
手柄与键盘兜底。

**Q6：计时准吗？切后台、暂停、长时间挂起会怎样？杀进程呢？**
A：计时采用时间戳 + 截止时间模型：运行中按 `deadlineEpochMs - now` 倒数，
暂停冻结剩余毫秒，恢复时按当前时间重建截止时间；一次大的后台 tick 会
级联补算「专注到点 → 自动开休息」，不会吃掉休息时间。这些边界由
`PomodoroEngineTest` 锁定。已知边界：进行中的计时块状态只在进程内存，
进程被系统杀死后不恢复该块（回到 READY），但已完成 / 提前结束的会话与
木鱼计数都已原子落盘，重启后 W2 与当日计数保留；`onStop` 会把日志
强制刷盘。用户手动改系统时间会影响基于 epoch 的截止判断，这是所有
时间戳计时的共同前提。

**Q7：无障碍做得怎么样？**
A：已实现并由代码 / 测试支撑的部分：所有主操作命中区 ≥60 dp、相邻控件
≥16 dp；使用 Compose 标准焦点与 `contentDescription` 语义；提供 1.15×
大字号档、「降低透明度」实底高对比、「减少动效」（木鱼回弹 / 粒子降级为
单次闪光）；物理键盘全映射与 Esc / 手柄 B 逐层返回；默认关闭悬停震动
避免疲劳。诚实的局限：我们没有做 TalkBack / 屏幕阅读器的真机认证，
眼动捏合的成功率受佩戴、瞳距与环境光影响，所以路演 runbook 准备了
手柄与键盘降级路径。

**Q8：开源协议、提交状态和后续计划？**
A：产品代码以 MIT 发布（`LICENSE`），音频为 CC0 或自合成，第三方许可与
来源台账完整，仓库公开（README 中有仓库地址）。Vibe Lab / Space Program
的 App ID、云端提交与最终表单由维护者本人完成；当前版本 `0.1.0`，
无内购、无账号、无网络依赖。后续优先级是：在 Space Pro 上按
`docs/SPEC.md` §11.4 完成 30 分钟真机 soak 与 <3 分钟实拍、用真机
2560×1440 帧替换商店物料中的 JVM 帧、根据真机采样调帧预算与热表现。

---

## 5. 路演当天检查清单

- [ ] Space Pro 电量 ≥80%、头带佩戴舒适、瞳距调好；手柄电量充足。
- [ ] 已安装当前候选 APK（debug 或本地签名 release），启动一次确认 W1 正常。
- [ ] 媒体音量可闻；木鱼音效开；需要的话已按 §2.1 设好 1 分钟自定义与呼吸默认。
- [ ] 完整彩排 §2 全部步骤至少一遍，计时确认 3 分钟内可走到 S12。
- [ ] 备好手柄；如有物理键盘提前配对并测试 `Space / K / S / G / Esc`。
- [ ] 投屏 / 录屏环境就绪；仓库 README、`store/` 海报与详情图可离线打开。
- [ ] 熟悉 §2.3 异常处理与 §4 诚实口径：未做真机 soak 的部分不夸大。
