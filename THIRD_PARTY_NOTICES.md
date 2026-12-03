# 第三方许可与来源台账（THIRD_PARTY_NOTICES）

FocusSpace 专注舱（包名 `io.github.boulea7.focusspace`，仓库 `github.com/Boulea7/focusspace-xr`）的产品代码与原创素材采用 **MIT License**（Copyright (c) 2026 Boulea7，全文见仓根 `LICENSE`）。本文件登记以**快照复制（vendoring）**方式引入的姊妹项目代码、平台依赖与素材许可。

## 1. Vendored 代码快照台账

### 1.1 云息 Cloudbreath 纯 Kotlin 呼吸领域内核（MIT）

| 项 | 记录 |
| --- | --- |
| 来源项目 | 云息 / Cloudbreath（独立应用，包名 `io.github.boulea7.cloudbreath`） |
| 来源仓库 | https://github.com/Boulea7/cloudbreath-xr |
| 快照来源 commit | `b49d7bd5fbd58a345b79070e411c0611246b2bf3`（复制时 cloudbreath-xr 的 HEAD 树状态） |
| 内核首次引入 commit | `d4be6cfde119a8ab80f3e408aae578b01615dab2`（`feat(core): add pure Kotlin breathing domain core with JVM tests`） |
| 复制日期 | 2026-12-04 |
| 许可 | MIT License，Copyright (c) 2026 Boulea7（全文见本文件 §3） |
| 集成方式 | 快照复制到本仓，**不做 Gradle / 构建依赖**，不抽共享库；两个产品保持独立仓库、独立应用 |
| 包名迁移 | `io.github.boulea7.cloudbreath.core` → `io.github.boulea7.focusspace.breath` |
| 逻辑变更 | 无；类名、常量、相位表、边界语义与测试断言保持原样；每个主源文件头加 `FOCUSSPACE-VENDOR` 标记，测试文件头加 `FOCUSSPACE-VENDOR-TEST` 标记 |

复制的主源文件（`app/src/main/kotlin/io/github/boulea7/focusspace/breath/`）：

- `Clock.kt` —— `Clock` / `SystemClock` / `CloudbreathTime`（毫秒常量与 `mm:ss` 取整格式）；
- `BreathPatterns.kt` —— `BreathMode` / `Phase` / `PhaseSegment` / `BreathPattern` / `BreathPatterns` 三模式常量与相位表；
- `BreathTimeline.kt` —— `BreathFrame` / `BreathTimeline.frame(...)` 纯相位时间线；
- `BreathMotion.kt` —— `BreathMotion` 相位包络（缩放 / 透明度 / 减动效线性曲线）。

复制的 JVM 测试（`app/src/test/kotlin/io/github/boulea7/focusspace/breath/`）：

- `BreathPatternsTest.kt`（10 个用例）、`BreathTimelineTest.kt`（9 个用例）、`BreathMotionTest.kt`（7 个用例），共 **26** 个用例，包名迁移后随 `testDebugUnitTest` 全部通过。

常量与云息逐值一致并由测试锁定：方块 `box` 吸/屏/呼/屏各 `4000 ms`（周期 `16000 ms`）；`478` 为吸 `4000` / 屏 `7000` / 呼 `8000`（周期 `19000 ms`）；共振 `resonant` 吸 `5500` / 呼 `5400`（周期 `10900 ms`，约 5.5 次/分）。

**未复制**云息的 `BreathSession` / `CheckIn` / `Journal*` / `CloudbreathCalendar` / 设置模型 / 全部 Compose UI / `AmbientMixer`，以及 `spatial/SpatialHapticFeedback.kt`、`spatial/SpatialAudioCuePlayer.kt` 等 Android/Spatial 适配层（FocusSpace 将在自己的 UI 里程碑按本仓 `docs/SPEC.md` 另行适配；仓内现有 `spatial/` 模板文件来自 vibelab-starter 脚手架）。

**默认值差异说明**：FocusSpace SPEC §7 规定呼吸引导默认模式为 `box`。vendored `BreathMode.fromId(...)` 对未知值的回退默认仍是云息快照原样的 `RESONANT`（快照逻辑不得改动，且其测试锁定该行为）；FocusSpace 在自己的 `core/FocusSettings.normalized()` 与 `breathMode()` 中以本产品默认 `BreathMode.BOX` 处理未知 / 缺失的持久化 `breathMode` 值。

## 2. 平台依赖与构建组件

- **PICO Spatial SDK 6.3.4**（`com.pico.spatial:bom` 及 `core` / `foundation` / `ui.platform` / `ui.foundation` / `ui.design` / `ui.sense` / `ui.tracking`）：PICO 专有 EULA 平台依赖，Gradle 从 `https://artifact.bytedance.com/repository/Volcengine` 拉取 AAR；本仓不提交、不再分发 SDK 二进制（`.gitignore` 排除 `*.aar`、`build/`、`.gradle/`、`local.properties`）。构建需可访问该仓库并接受 PICO 开发者协议。
- **AndroidX** `core-ktx 1.13.0`、`appcompat 1.6.1`、`annotation 1.7.0`：Apache License 2.0。
- **Kotlin 2.1.20** 与 Kotlin Compose 编译器插件：Apache License 2.0；Compose 运行时版本由 PICO Spatial BOM 对齐。
- **JUnit 4.13.2**（`junit:junit`，仅 `testImplementation`）：Eclipse Public License 1.0。
- **org.json:json:20240303**（仅 `testImplementation`，用于 JVM 单测中的真实 `org.json`；主代码使用 Android 框架内置 `org.json`）：JSON License（MIT 风格，含 “Software shall be used for Good, not Evil” 条款）。
- 本项目不引入 Media3、Room、DataStore、Coil、Glide、OkHttp、Retrofit、Firebase、崩溃/分析 SDK，也不引入任何 GPL/LGPL/AGPL 依赖。

## 3. MIT License 全文

以下 MIT 许可适用于 §1 的 Cloudbreath 快照代码以及 FocusSpace 仓库内的产品代码与原创素材（Copyright (c) 2026 Boulea7）：

```
MIT License

Copyright (c) 2026 Boulea7

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## 4. 音频与视觉素材

CC0-1.0 音频（雨 / 林鸟 / 风循环、阶段轻铃、完成音）与本项目用 `tools/gen_audio.py` / `tools/gen_woodfish.py` 固定种子离线合成的 WAV（MIT）的逐条路径、原始 URL、作者、许可与复制日期，将在音频资产入库时登记于仓根 `ASSET_CREDITS.md`，并与 `app/src/main/assets/audio/` 内文件一一对应。当前领域核心提交不包含音频资产。
