# 素材致谢与许可 / Asset Credits — FocusSpace 专注舱

FocusSpace 完全离线分发，所有随 APK 打包的音频均为 **CC0 1.0（Public Domain
Dedication）** 素材或本项目用固定种子脚本离线合成的原创 WAV（MIT）。
产品代码与原创矢量 / Canvas 图形以 [MIT License](LICENSE) 发布
（Copyright (c) 2026 Boulea7）。复制日期：**2026-12-04**。

CC0 无法定署名义务；按本机 CC0 素材库 `~/Developer/Personal/pico-asset-library`
（其 `audio/manifest.json` 记录文件级许可与来源）的台账建议，在此逐条致谢作者与来源。
5 条 CC0 `.ogg` 与姊妹项目云息 Cloudbreath（`cloudbreath-xr`，同一作者、同一 MIT
生态）所打包文件**逐字节相同**（SHA-256 见下表），并已在云息 `ASSET_CREDITS.md`
登记；本仓按 SPEC §8 重新登记路径、原始 URL、作者、许可与复制日期，一一对应。

**未复制任何 CC-BY / OGA-BY / CC-NC / GPL / LGPL / AGPL 素材**（素材库中
Packsmithy、Gregor Quendel、Eric Matyas、Brylie Christopher Oxley 等署名组均未使用）。
不包含任何现有品牌素材、法器录音或宗教相关音频。

## 1. CC0 循环 / 提示音频（`app/src/main/assets/audio/`）

| 仓库内路径 | 用途 | 原始文件 / 来源 | 作者 | 许可 | 大小 | SHA-256（前 16 位） |
| --- | --- | --- | --- | --- | --- | --- |
| `ambient_rain.ogg` | 雨音景循环（默认开启，音量 40%） | OpenGameArt 包「30 CC0 SFX Loops」中的 `rain.ogg`；<https://opengameart.org/content/30-cc0-sfx-loops> | rubberduck（OpenGameArt） | [CC0-1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 189,015 B | `8d153f3f6ee26648` |
| `ambient_birds.ogg` | 林鸟音景循环（默认关闭，50%） | Freesound #427085 `427085_black-river-phonogram_forest-birds-singing_hq.ogg`；<https://freesound.org/people/Black_River_Phonogram/sounds/427085/> | Black_River_Phonogram | [CC0-1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 519,677 B | `e687b6a432af5ef8` |
| `ambient_wind.ogg` | 风音景循环（文件名标注 loopable；默认关闭，50%） | Freesound #638434 `638434_the-isot-is-back_cold-howling-wind-breeze-loopable_hq.ogg`；<https://freesound.org/people/The_Isot_is_Back/sounds/638434/> | The_Isot_is_Back | [CC0-1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 447,600 B | `e8313f47f086e726` |
| `cue_bell.ogg` | 呼吸相位切换 / 休息结束轻铃（受「阶段提示音」开关与音量控制，默认 35%） | Freesound #846674 `846674_nikoletb_little-bell_hq.ogg`（Little bell）；<https://freesound.org/people/NikoletB/sounds/846674/> | NikoletB | [CC0-1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 134,784 B | `d249a7e6f9f264dd` |
| `complete_jingle.ogg` | 专注块自然完成时的完成轻音 | Freesound #619840 `619840_cogfirestudios_achievement-accomplish-jingle-app-ui_hq.ogg`（Achievement / Accomplish jingle app UI）；<https://freesound.org/people/CogFireStudios/sounds/619840/> | CogFireStudios | [CC0-1.0](https://creativecommons.org/publicdomain/zero/1.0/) | 39,483 B | `d918c3bc70436745` |

复制方式：`cp` 自 `/Users/ln/Developer/Personal/cloudbreath-xr/app/src/main/assets/audio/`
（该目录文件又复制自 `~/Developer/Personal/pico-asset-library/audio/` 已校验台账）。
5 条 OGG 合计约 1.27 MiB。所有 `.ogg` / `.wav` 已在 `app/build.gradle.kts` 的
`androidResources.noCompress` 中声明，以 Stored 方式打包，供 `MediaPlayer` /
`SoundPool` 经 `AssetFileDescriptor` 直接读取。

## 2. 程序合成音频（本项目原创，MIT）

以下 WAV 由仓库内 Python 标准库脚本用**固定随机种子**离线生成，16-bit PCM 单声道
22050 Hz，可一键再生成并与入库产物逐字节比对（`testDebugUnitTest` 中的
`AudioGeneratorReproTest` 会重新生成到临时目录并比较字节、校验木鱼文件 < 60 KB
与噪声首尾样本差）。

| 仓库内路径 | 生成脚本 | 种子 / 方法 | 许可 | 大小 |
| --- | --- | --- | --- | --- |
| `white_noise.wav` | `tools/gen_audio.py` | 固定种子 `20261204`，均匀白噪 4.0 s，峰值归一 0.62，首尾余弦交叉淡化并强制 `samples[0]==samples[-1]` 无缝 | MIT（FocusSpace 原创） | 176,444 B |
| `brown_noise.wav` | `tools/gen_audio.py` | 固定种子 `20261205`，泄漏积分（leak 0.9985）棕噪 4.0 s，去直流 + 同样无缝接缝 | MIT（FocusSpace 原创） | 176,444 B |
| `woodfish_clear.wav` | `tools/gen_woodfish.py` | 种子 `7101` 敲击头噪声 + 加法木质体（920→610 Hz 指数下滑，partials 1/2/2.76/4.1，τ≈105 ms），0.32 s | MIT（FocusSpace 原创） | 14,156 B |
| `woodfish_deep.wav` | `tools/gen_woodfish.py` | 种子 `7102`，300→168 Hz 低沉共鸣（τ≈230 ms），0.55 s | MIT（FocusSpace 原创） | 24,298 B |
| `woodfish_bell.wav` | `tools/gen_woodfish.py` | 种子 `7103`，1568 Hz 引磬式非谐和金属分音（1/2/2.74/5.4/8.9），0.70 s | MIT（FocusSpace 原创） | 30,912 B |

再生成命令（仅用 Python 标准库）：

```sh
python3 -I tools/gen_audio.py
python3 -I tools/gen_woodfish.py
```

脚本默认写入 `app/src/main/assets/audio/`，也可用 `--out <dir>` 输出到临时目录。
合成音不使用任何录音或第三方采样；木鱼造型本身是 Compose Canvas 原创暖木色绘制
（亮 `#D9A066` → 主木 `#C98A4B` → 暗纹 `#8F5E33`），不复制任何现有电子木鱼
App、品牌素材或特定法器外观。

## 3. 系统音效（非打包素材）

UI 提交反馈（选择 / 点击 / 关闭 / 成功）可使用 PICO Spatial SDK 的系统音效
`com.pico.spatial.ui.platform.SpatialAudioEffectPlayer.playSystem(SpatialSoundEffect.*)`，
由 PICO OS 6 系统提供，不属于本仓库分发的音频文件。木鱼敲击、声景循环与阶段提示音
全部使用上表打包资产，不依赖系统音效。

## 4. 图标与视觉素材

- 声景五通道线性图标（雨、林鸟、风、白噪、棕噪）与木鱼、光环、粒子、7 日柱状图、
  月历均为仓库内 Compose Canvas / 自绘矢量原创绘制（见
  `app/src/main/kotlin/io/github/boulea7/focusspace/ui/FocusIcons.kt` 与各屏幕
  Canvas），无 emoji、无第三方图标包。
- 启动器 / R1001 三层 1024 图标与商店图为 **FocusSpace 原创暖木木鱼品牌源**：
  `store/source/icon-source-1024.png` 由 `tools/make_woodfish_source.py` 用 Pillow
  按 `FocusTokens` 暖木色（`#D9A066 → #C98A4B → #8F5E33`）与应用内
  `WoodfishPad.drawWoodfishBody` 同一造型语言（椭圆木身、木纹弧、左上高光、
  刻缝与两端刻口、暖投影、淡金光晕）以 4× 超采样离线绘制，透明背景、无任何
  现有电子木鱼 App / 品牌素材。再运行 `tools/make_icon.py --accent '#2E5BFF'`
  生成 `store/icon-1024.jpg`、`app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png`、
  `drawable/icon_3d_layer_{0,1,2}.png` 与 `icon_3d_sdf_{0,1,2}.png`、
  `values/drawables_3d.xml`，脚本内置 PXRC-R1001 内切圆 alpha=255 红线校验。
- `store/poster-2560x1440.jpg` 与 `store/detail-1.jpg` 由 `tools/make_poster.py`
  以 `--screenshot store/screens/real-desk-fish-strike-zh.png` 合成，嵌入的是
  应用自身 Compose UI 在 JVM 上的真实渲染帧（Roborazzi 产出的
  `store/screens/real-*.png`，共 7 张，均为仓库内跟踪文件）；
  `store/square-poster-1024.jpg` 为品牌图标锁定图。不带 `--screenshot` 运行
  脚本时，才使用脚本内置的原创 W1/W2 品牌 mock 作为回退。上述渲染帧是 JVM
  渲染而非 PICO Space Pro 头显真机截图；字体使用 `tools/fonts/` 内 OFL 字体
  （Noto Sans SC，SIL OFL 1.1）。
  提交 Vibe Lab / Space Program 前，`store/detail-1.jpg` 等详情图仍应替换 /
  扩充为 PICO Space Pro 真机 2560×1440 截图（可用 `--screenshot` 传入），见
  `store/README.md`。
- PICO 6.3.4 内置 `PicoIcons`（Gear / Grid 等）为平台 SDK 自带图标集，随
  PICO Spatial SDK EULA 提供，不在本仓再分发。
