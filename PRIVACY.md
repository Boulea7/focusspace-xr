# 隐私政策 / Privacy Policy — FocusSpace 专注舱

生效日期：2026-12-04
适用产品：FocusSpace 专注舱（包名 `io.github.boulea7.focusspace`，PICO Space Pro /
PICO Vibe Lab 分发的空间专注工具）。

FocusSpace 的设计原则是**完全离线、无账号、无数据收集**。本政策说明本应用实际
访问的数据与权限。

## 1. 权限与网络

- 本应用**不申请 `android.permission.INTERNET` 或任何网络权限**，运行期间不建立
  任何网络连接；应用内没有任何遥测、统计上报、崩溃上报、广告或云同步 SDK。
- 对构建产物合并清单的核验（`aapt2 dump permissions` 与
  `merged_manifest/.../AndroidManifest.xml`）显示，合并后清单中唯一的
  `uses-permission` 是
  `io.github.boulea7.focusspace.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`。
  该权限由 AndroidX 库在构建时自动生成，是应用自有、`signature` 保护级别的
  内部权限，用于安全的动态广播接收器，**不授予网络或任何用户数据访问能力**。
- 本应用不申请相机、麦克风、位置、通讯录、存储、身体/手部/眼部追踪等运行时
  权限。PICO Spatial SDK 的头显追踪能力以 `uses-feature android:required="false"`
  声明，缺失时应用仍可使用手柄与键盘操作。

## 2. 数据存储（全部留在本机）

| 数据 | 位置 | 说明 |
| --- | --- | --- |
| 偏好设置（语言、字号、透明度、触觉/提示音、声景开关与音量、番茄配置、呼吸模式、教练提示已读） | `SharedPreferences` 文件 `focusspace_settings`（应用私有目录） | 仅保存在本机，使用 `apply()` 异步写入 |
| 专注记录、番茄数、木鱼计数、连击、月历打卡 | `filesDir/focusspace/focus-log.json`（同目录另有原子写入用 `.tmp`、备份 `.bak` 与损坏隔离文件 `focus-log.corrupt-*.json`） | 纯本地 JSON，单线程串行落盘；不上传 |
| 教练提示关闭标记 | 同一个 `SharedPreferences` | 仅一个布尔值 |

- 清单设置 `android:allowBackup="false"`，系统云备份不会包含本应用数据。
- 卸载应用会删除上述全部应用私有数据。
- 应用内「设置 → 数据 → 清空全部统计」会删除 `focus-log.json`、`.bak`、`.tmp`
  及隔离文件并重置内存统计；语言与偏好设置保留。
- 当本地记录文件来自更新版本的 schema 时，应用进入只读降级状态并在主窗口顶部
  提示，不会覆盖或删除该高版本文件。

## 3. 音频与素材

- 随包音频中，雨 / 林鸟 / 风循环与阶段提示铃、完成音为 **CC0 1.0** 素材
  （来源与作者见 `ASSET_CREDITS.md`）；白噪、棕噪与三种木鱼音色由仓库内脚本
  用固定随机种子离线程序合成（MIT）。
- 图标、海报与界面图形为项目原创或仓库内 Compose Canvas / 脚本绘制，不含任何
  第三方品牌素材、录音或用户内容。

## 4. 平台运行时

应用基于 PICO Spatial SDK 6.3.4（PICO OS 6 平台运行时）构建，空间窗口、
注视/捏合交互、触觉与系统音效由 PICO 平台提供；这些平台组件的数据行为遵循
PICO 平台自身的隐私政策，本应用不通过它们收集或外传任何个人数据。

## 5. 儿童与敏感信息

本应用为通用效率工具，不面向儿童定向收集数据，不包含账号、社交或 UGC 功能，
不收集姓名、手机号、邮箱、位置、设备标识符或任何敏感个人信息。

## 6. 隐私查询与投诉

如对本政策或本地数据有任何疑问，可通过公开仓库的 Issue 联系维护者：

- <https://github.com/Boulea7/focusspace-xr/issues>

反馈时请勿在 Issue 中粘贴密码、令牌或个人敏感信息。本应用不设服务端，因此
不存在需要服务端删除的账户数据；删除本机数据的方式见第 2 节（应用内清空或
卸载）。

## 7. 政策更新

本政策随版本更新时会在本文件与仓库提交记录中更新；应用内「设置 → 关于」
展示离线与零权限说明。

---

## English summary

FocusSpace is a fully offline PICO Space Pro focus companion (Pomodoro timer,
five-track mixable soundscape, original wooden-fish toy, breathing guide and a
statistics window). It requests no `INTERNET` permission and makes no network
connections; the only merged-manifest permission is the AndroidX-auto-generated,
signature-level `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. There are no accounts,
analytics, crash reporters, ad SDKs or cloud sync. Settings live in
`SharedPreferences("focusspace_settings")`; statistics live only in
`filesDir/focusspace/focus-log.json`. `allowBackup=false`; uninstall removes all
data, and in-app "Clear all statistics" deletes the log files. Audio is CC0 or
locally synthesized; artwork is original. Privacy questions:
<https://github.com/Boulea7/focusspace-xr/issues>.
