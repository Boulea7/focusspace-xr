# 专注舱 FocusSpace · 30 分钟稳定性 Soak 清单（SOAK CHECKLIST）

> 用途：满足赛事「连续 30 分钟无崩溃运行」要求，并把稳定性审计结论落到可复跑的
> 自动化仿真与维护者本人执行的头显协议上。
> 事实口径：所有代码位置均为仓库相对路径；自动化流程**不运行 adb、不操作正在使用
> 的头显**。§2 的 `adb` 命令只由维护者本人在 Space Pro 上执行。仓库当前没有真机
> soak 记录，本文不把 JVM 仿真结果冒充真机结论。
> 关联文档：[`ROADSHOW.md`](ROADSHOW.md)（路演 Runbook 与诚实问答）、
> [`SPEC.md`](SPEC.md) §11.4（早期验收协议）、[`../README.md`](../README.md)。

---

## 1. 两层验证

| 层 | 载体 | 覆盖 | 边界 |
| --- | --- | --- | --- |
| 纯 JVM 确定性仿真 | `app/src/test/kotlin/io/github/boulea7/focusspace/soak/SoakSimulationTest.kt` | 45 模拟分钟、固定种子、假时钟驱动的核心状态机 / 持久化 / 统计边界 | 不含 Android Handler、Compose 渲染、真实音频与 PICO 输入 / 触觉 / 热 |
| Robolectric 资源生命周期 | `app/src/test/.../audio/SoundscapeMixerLifecycleTest.kt` | 五个声景通道与 SoundPool 的创建驱动 / 暂停 / 释放幂等 | 沙箱无真实 MediaPlayer / asset-fd 管线，创建失败路径按设计吞掉 |
| 头显真机 soak | 本文 §2 协议，维护者执行 | 真实 30 分钟墙钟、音频、输入、GPU、内存、温度 | 仓库内尚无执行记录，结果需回填 |

核心控制器 `state/FocusController.kt` 是 Android 绑定的薄编排层（Context、
`Handler(Looper.getMainLooper())`、音频播放器、SharedPreferences）；它在会话期间
驱动的全部状态机都在纯 JVM 的 `core/` 包：`PomodoroEngine`、`FishStats`、
`FocusLogRepository` + `FocusLogStore`、`FocusStats`、`FocusSettingsCodec`。
`SoakSimulationTest` 以与 `FocusController` 相同的意图顺序和事件处理（追加带音量
快照与本块木鱼数的会话、推送鱼聚合、设置 codec 往返）驱动这些类。

---

## 2. 头显 30 分钟 Soak 协议（维护者本人执行）

### 2.1 开始前准备

1. 由维护者本人安装当前候选包（自动化不执行 adb）：
   ```sh
   cd ~/Developer/Personal/focusspace-xr
   adb devices                       # 确认 Space Pro 在线
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   # 或 ./gradlew assembleRelease -Pvibelab.localDebugSigning=true 后安装 app-release.apk
   ```
2. 头显电量 ≥ 80%，佩戴舒适、瞳距调好；右手柄电量充足；媒体音量调到约 60%；
   如有物理蓝牙键盘可配对（兜底输入）。
3. 准备 Mac 终端采样目录，开始抓 logcat（另开一个终端）：
   ```sh
   PKG=io.github.boulea7.focusspace
   adb logcat -c
   adb logcat -v time FocusController:* FocusWoodfish:* FocusSoundscape:* \
     FocusCue:* AndroidRuntime:E ActivityManager:I *:S > soak-logcat-$(date +%Y%m%d-%H%M).txt
   ```
4. 冷启动应用，确认 W1 首屏（计时环 + 木鱼双栏、底部 CTA）正常；记录初始内存：
   ```sh
   adb shell pidof $PKG                 # 记录 PID，全程应不变
   adb shell dumpsys meminfo $PKG | sed -n '1,45p'   # 采样 M0
   ```

### 2.2 30 分钟业务脚本与每 5 分钟采样表

以**真实默认 25/5 配置**为主线（30 分钟恰好覆盖一个完整专注块 + 休息）；
另建议用「自定义 1 分钟 / 短休 1 分钟」再跑一轮压缩循环验证多轮 cadence
（该压缩路径已由 JVM soak 高密度覆盖，真机轮可选）。

| 时间 | 业务动作（真实操作） | 重点观察 | 采样 |
| --- | --- | --- | --- |
| 0:00 | 冷启动；点「开始专注」（默认 25/5，显示 `25:00` 倒数） | 环开始倒数、CTA 变「暂停 / 结束」、配置锁定 | M0 meminfo；记 PID |
| 0:00–5:00 | 打开 W2 统计窗看四大数字 / 7 日图后关闭；顶栏切 EN 再切回「中」；打开设置 Subwindow 浏览后 `Esc` 关闭；注视木鱼捏合 / `K` 敲约 20 次（含每秒连点）；打开「雨」「林鸟」，雨音量拖到约 60% | 双语即时切换无错位；木鱼声 / 回弹 / 金光 / 触觉；雨声鸟鸣可闻且与木鱼叠加；无明显卡顿 | **5:00 M1**：`dumpsys meminfo`、`dumpsys gfxinfo` |
| 5:00–10:00 | 间歇敲木鱼几组；约 8 分钟时「暂停」10 秒再「继续」；对「雨」开关快速连点 5 次（淡变竞态） | 暂停时数字冻结、声景淡出暂停；继续后无缝接续；快速开关不丢声道、不留静音；无音频 dropout | **10:00 M2**：meminfo + gfxinfo；听音频连续性 |
| 10:00–15:00 | 打开 / 关闭「风」轨；打开 W2 翻到上月再回当月，`Esc` 关 W2；继续专注 | 月历 42 格重算正常、不可翻到未来月；W2/W1 数字一致；输入无丢失 | **15:00 M3**：meminfo + `dumpsys thermalservice`（T1）；主观摸温度 |
| 15:00–20:00 | 再敲若干组连击（2 秒窗口内 x2–x5 徽章）；进设置打开「休息呼吸引导」默认开关、模式保持方块 4-4-4-4 | 连击徽章 / 金色增强正常；设置持久化；无掉帧、无手柄 / 注视输入失联 | **20:00 M4**：meminfo + gfxinfo + thermalservice（T2） |
| 20:00–25:00 | 保持佩戴与操作，等待 25 分钟块自然到点（期间可继续敲鱼 / 声景） | **25:00 到点瞬间**：完成面板 + 完成铃 + 成功触觉；引擎自动开 5 分钟短休；呼吸环与「吸气 / 呼气」相位文字出现，相位切换轻铃 | **25:00 M5**：meminfo；确认 logcat 无异常 |
| 25:00–30:00 | 观察呼吸 2–3 个相位；约 28 分钟点「跳过休息」（或等其自然结束）；回到 READY 后确认轮次推进为「第 2 / 4 轮」；再敲木鱼 5 次 | 跳过休息落账（标记已跳过）；轮次 / 周期推进正确；30 分钟内声景与木鱼音频始终可用 | **30:00 M6**：meminfo + gfxinfo + thermalservice（T3）；停止 logcat 抓取 |
| 30:00 后 | 可选持久化验证：`adb shell am force-stop $PKG` 后重新启动，打开 W2 确认今日记录 / 木鱼数仍在 | 原子落盘与重启恢复 | 记录重启后 PID 与 W2 数字 |

### 2.3 采样命令速查（维护者本人在 Mac 终端执行）

```sh
PKG=io.github.boulea7.focusspace
adb shell pidof $PKG                                  # PID 全程不变 = 未崩溃重启
adb shell dumpsys meminfo $PKG                        # TOTAL PSS / Java Heap / Native Heap
adb shell dumpsys gfxinfo $PKG                        # Total frames / Janky frames / 90th/99th percentile
adb shell dumpsys thermalservice                      # 当前 Thermal Status（0=NONE..4=CRITICAL）
adb shell dumpsys activity activities | grep -i focusspace
adb logcat -d -v time | grep -E "FocusController|FocusWoodfish|FocusSoundscape|FocusCue|AndroidRuntime|ANR in"
```

`dumpsys gfxinfo` 的 Janky 统计为进程启动累计值；每个采样点可先 `adb shell dumpsys gfxinfo $PKG reset`
再观察下一个 5 分钟窗口（reset 不影响应用）。

### 2.4 通过 / 失败判据

**通过（全部满足）：**

- 30 分钟内 `logcat` 无 `FATAL EXCEPTION`、无 `ANR in io.github.boulea7.focusspace`；
  `pidof` PID 全程不变（无崩溃重启）。
- 六个 meminfo 采样点的 TOTAL PSS 无单调线性爬升：允许波动，末值相对 M0 增幅
  < 20%，且 Java / Native Heap 不出现每 5 分钟持续上涨的泄漏趋势。
- gfxinfo 各 5 分钟窗口 Janky frames 占比 < 5%（静态界面应接近 0；木鱼特效 /
  呼吸环时段允许少量 jank），无持续 missed vsync 风暴。
- `thermalservice` 状态不高于 `MODERATE`（2）且无因热降频导致的可感知卡顿；
  头显外壳无异常烫手感。
- 主观项：声景连续播放无 dropout / 爆音；注视捏合、手柄射线扳机、键盘
  （`Space / K / S / G / [ ] / Esc`）全程响应，无输入丢失；无明显卡顿。
- 业务闭环完整：至少 1 个专注块自然完成 → 休息（呼吸）→ 跳过或自然结束 →
  轮次推进；force-stop 重启后 W2 历史与木鱼计数保留。

**失败（任一即不通过，按 §3 代码位置排查并修复后重跑）：**

- 任何崩溃 / ANR / 进程重启；
- 内存单调增长且末值增幅 ≥ 20% 或出现 OOM / 内存告警；
- 持续 jank（窗口 jank 占比 ≥ 10%）、音频中断、输入链路失效、热限流明显；
- 计时 / 轮次 / 落盘与预期不符。

跑完后把 M0–M6 数值、jank 比例、thermal 状态与 logcat 结论回填到本文件
§5 或新建 `docs/soak-results-<日期>.md` 并在本节链接。

---

## 3. 30 分钟风险审计 → 代码位置与处置

| 风险类别 | 代码位置（仓库相对路径） | 现状与缓解 | 本次处置 / 测试 |
| --- | --- | --- | --- |
| 无限动画每帧分配 | `app/src/main/kotlin/.../ui/WoodfishPad.kt:123-131`（~60 Hz 帧时钟，仅 `bursts` 非空时写 `nowMs`，空转只 `delay(16)`）；`WoodfishPad.kt:134-152`（每次敲击重启有限回弹动画）；`ui/TimerRing.kt:60-123`（Canvas 纯由 200 ms `TimerFrame` 驱动，无无限动画）；`WoodfishPad.kt:348-351`（徽章 180 ms 有限 tween）；`ui/FocusDesk.kt:365-378`（一次性锚定 `LaunchedEffect`）；`audio/SoundscapeMixer.kt:194-230`（800 ms 淡变 `ValueAnimator`，可取消 + 代际 guard） | 帧时钟协程随组合取消；特效列表有界；动画均为有限时长或由状态节拍驱动 | 审查通过，无需改码；Soak 驱动 289 个呼吸帧与 1050 次敲击路径 |
| 协程 / Handler 定时器未取消 | `state/FocusController.kt:80-89`（200 ms `tickRunnable`，`start()` 先 `removeCallbacks` 再 post）；`FocusController.kt:591-598`（`release()` 移除回调、释放音频、关闭 IO executor）；`WoodfishPad.kt:123,134`（`LaunchedEffect` 随组合取消）；`ui/StatsWindow.kt:116-118`（`DisposableEffect.onDispose` → `onStatsClosed`，后者有 `if (!statsOpen) return` 幂等 guard）；`ui/FocusDesk.kt:101-112`（`statsCloseAction` 注册 / 置空配对）；`spatial/SpatialAudioCuePlayer.kt:102-104`（`onDispose { release() }`） | 生产中 `FocusController` 是进程单例（`platform/FocusApplication.kt:23` 仅 `start` 一次），200 ms 节拍是设计内常驻心跳；`release()` 供测试 / 未来生命周期使用，生产不调用属进程生命周期回收 | Soak 以同步 tick 等价驱动；无重复控制器 |
| SoundPool / MediaPlayer / AudioTrack 未释放 | `audio/WoodfishPlayer.kt`（单 SoundPool `maxStreams=16`，`release()`）；`audio/StageCuePlayer.kt`（SoundPool 4 流，`release()`）；`audio/SoundscapeMixer.kt`（5 个通道各一个懒创建并复用的 `MediaPlayer`，`fades` 动画表，`release()` 停止 / 释放 / 清空并 `abandonAudioFocus`）；`spatial/SpatialAudioCuePlayer.kt:70-80`（`AudioResource.close()`）；`FocusController.release()` 汇总释放三个播放器 | 播放失败全部 `runCatching` 兜底，音频故障不影响计时 / 计数 / 触觉；`onActivityStopped` 暂停混音并强制刷盘 | **修复** `SoundscapeMixer.obtainPlayer` 失败路径 `AssetFileDescriptor` 可能不关闭（改为 try/finally + 失败释放 player）；新增 `SoundscapeMixerLifecycleTest`（2 用例） |
| 无界列表 / Map / 缓存 | `core/FocusModels.kt:105-115`（`FocusLogData.sessions` 持久历史，无保留上限——设计为用户完整记录；30 分钟真实使用为数十条，Soak 45 模拟分钟峰值 30 条）；`core/FishStats.kt:35-36`（按日 Map，每天一个键，Soak 跨午夜验证 ≤2 键）；硬上限：`core/FocusStats.kt:23-25` 周表恰好 7、`:51-55` 月历恰好 42 格、`core/FocusRules.kt:60` `MAX_RECENT_SESSIONS=20` 且 `FocusStats.recent` `take(20)`；`WoodfishPad.kt:139` 粒子 burst 上限 14 + 寿命清理；`core/FocusLogRepository.kt` 单文档 + `writeLock` 串行 | 所有 UI 派生结构都有硬 cap；原始日志随使用增长但分钟级会话密度低，且 JSON 原子落盘、可「清空全部统计」 | **修复** 新增 `core/StatsSnapshotCache.kt`：200 ms tick 不再对全量日志反复 groupBy / 排序，按文档实例 + 本地日缓存快照；新增 `StatsSnapshotCacheTest`（4 用例）；Soak 每秒校验 cap 并做 10 000 会话压力 |
| Bitmap 持有 | `app/src/main/kotlin` 全量 grep `Bitmap` = 0 处；PNG 仅出现在测试（Roborazzi）与 `tools/` Python 物料管线 | 主应用不创建 / 缓存 Bitmap；商店帧由 JVM 测试渲染到 `store/screens/` | 无风险 |
| 监听器重复注册 / 重组重复订阅 | `platform/FocusApplication.kt:25-40`（`registerActivityLifecycleCallbacks` 仅 Application.onCreate 一次）；`platform/LaunchActivity.kt:29-63`（Android 13+ `OnBackInvokedCallback` 注册与 `onDestroy` 反注册配对；API 32 走 `onBackPressed`）；`audio/SoundscapeMixer.kt:49-72`（单一 `focusListener` 字段）；Compose 侧 StateFlow 收集随组合生命周期、`DisposableEffect` 配对清理 | `launchMode="singleTask"` + `configChanges` 全配置，Activity 不因语言 / 密度 / 窗口变化重建；W2 关闭双路径经幂等 `onStatsClosed` | 审查通过；`ManifestGateTest` 锁定零权限与清单契约 |
| 持久化 / IO 风险 | `core/FocusLogStore.kt`（tmp 写 + flush + fsync → `.bak` 备份 → 原子 rename；损坏隔离；高版本 schema 只读）；`core/FocusLogRepository.kt:62-68`（daemon 单线程调度器 + 300 ms 合并 + `writeLock`）；`FocusController.kt:573-589`（`onActivityStopped` / `flushToDisk` 经 `submitAndAwait` 限时刷盘） | 写盘不在主线程；共享 tmp 由 writeLock 串行；存储失败不崩内存态 | Soak 执行 10 次 flush + 新 store 重载往返，业务文档逐字段相等；含 1 次清空 |
| 单点异常拖垮节拍 | `FocusController.kt:82-88`（tick 整体 try/catch，记录后仍重新调度）；音频 / 触觉调用全部 `runCatching` | 任一子系统失败不中断番茄状态机 | Soak 全程无异常 |

---

## 4. 自动化仿真结果（固定种子，可复跑）

复跑命令（与任务质量门同一环境）：

```sh
export JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \
       ANDROID_HOME=$HOME/Library/Android/sdk
cd /Users/ln/Developer/Personal/focusspace-xr
./gradlew --offline :app:testDebugUnitTest \
  --tests "io.github.boulea7.focusspace.soak.SoakSimulationTest" \
  --tests "io.github.boulea7.focusspace.core.StatsSnapshotCacheTest" \
  --tests "io.github.boulea7.focusspace.audio.SoundscapeMixerLifecycleTest"
```

本次实现的确定性结果（种子 `20261204`，JUnit XML `system-out` 中
`SOAK_REPORT` 行；两次同种子回放的计数与 `focus-log.json` 字节一致，由
`sameFixedSeedReplaysIdentically` 用例锁定）：

| 指标 | 值 | 指标 | 值 |
| --- | --- | --- | --- |
| 模拟步进 | 2700 秒（45 分钟）+ 3 次后台跳变共 11 分钟 = 3,360,000 ms | 种子动作数 | 2424（约每秒 0.9 次） |
| 木鱼敲击 | 1050（清空后口径） | 自然完成事件 | 20 |
| 提前结束 | 23 | 跳过休息 | 16 |
| 暂停 / 恢复 | 125 / 103 | 语言切换 | 13 |
| 设置变更 | 15 | 落盘重启往返 | 10 |
| 清空统计 | 1 | 呼吸帧驱动 | 289 |
| 日志峰值条数 | 30 | 鱼 Map 日键峰值 | 2（跨午夜） |
| 单场景墙钟 | 122 ms（整个 `SoakSimulationTest` 类 2 用例约 0.29 s，< 20 s 预算） | 新增测试 | 3 个类 / 8 个用例全绿 |

仿真内每秒断言：引擎帧 `remainingMs ≥ 0`、`activeElapsedMs ∈ [0, planned]`、
进度分数 ∈ [0,1]、`mm:ss` 非空；会话计数字段非负且不超 Int；鱼聚合总和与
`FishStats` 一致；每 120 秒断言周表 7 格、月历 42 格、最近记录 ≤ 20；
每 300 秒做一次「flush → 新建 `FocusLogStore`/`Repository` 重载」并逐字段比较
会话与鱼 Map；另用 10 000 条合成会话压测派生结构 caps。

**覆盖：** 番茄状态机全部迁移（READY/RUNNING/PAUSED、自然完成自动开休息、
短 / 长休 cadence 与轮次 / 周期推进、大时间跳变级联、暂停冻结 / 恢复重建
截止时间、提前结束落账、跳过休息）、木鱼 2 秒连击与按日聚合 / 跨午夜分桶、
中英语言切换与 `FocusSettingsCodec` 往返、日志原子保存 / 重载 / 清空、呼吸
纯内核帧不变量、所有列表 / Map / 缓存硬上限。

**不能覆盖（由 §2 真机协议与既有 Robolectric / 截图测试补充）：** 真实
`Handler` 200 ms 节拍与 Compose 重组 / 光栅化、`SoundPool` / `MediaPlayer`
真实出声与音频焦点、PICO 注视捏合 / 手柄射线 / 触觉、真实文件系统 fsync /
rename 与闪存压力、30 分钟墙钟下的 CPU / GPU / 内存 / 热表现与系统调度。
因此赛事要求的「30 分钟无崩溃」最终以维护者按 §2 在 Space Pro 上的执行记录
为准；本文件与仿真只提供代码级回归证据和可照做的真机协议。

---

## 5. 真机结果回填区（维护者执行后填写）

| 采样点 | 时间 | PID | TOTAL PSS (KB) | Java Heap | Native Heap | Janky %（窗口） | Thermal status | 备注 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| M0 | 0:00 |  |  |  |  | — |  |  |
| M1 | 5:00 |  |  |  |  |  |  |  |
| M2 | 10:00 |  |  |  |  |  |  |  |
| M3 | 15:00 |  |  |  |  |  |  |  |
| M4 | 20:00 |  |  |  |  |  |  |  |
| M5 | 25:00 |  |  |  |  |  |  |  |
| M6 | 30:00 |  |  |  |  |  |  |  |

- 崩溃 / ANR：待填（无 / 有，附 logcat 文件名）。
- 音频 dropout / 输入丢失 / 卡顿 / 温度主观结论：待填。
- 重启持久化验证：待填。
- 结论：通过 / 不通过；若不通过，关联修复提交与重跑日期。
