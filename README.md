# OnePlus Ace 3 Pro Screen Recorder Enhancer

English | [中文说明](#中文说明)

An LSPosed module for enhancing the built-in ColorOS/OxygenOS screen recorder on the OnePlus Ace 3 Pro.

This project is device and ROM specific. It has only been tested on OnePlus Ace 3 Pro with `com.oplus.screenrecorder`. The current release is focused on the official screen recorder update `16.7.2`.

## Features

- Forces the built-in recorder to use the device native recording size when available.
- Replaces bitrate choices with `16 / 20 / 24 / 30 / 50 Mbps`.
- Adds a launcher/config screen for bitrate and bitrate mode.
- Supports `Auto`, `CBR`, and `VBR` mode selection.
- Uses module preferences, Android/media marker files, and a read-only provider so `WRITE_SETTINGS` is not required.
- Rewrites bitrate before recorder config creation and again before `MediaCodec.configure`.
- Hooks the updated Oplus Screen Recorder `16.7.2` classes: `e4.h`, `e4.b`, `i4.o`, `i4.e`, `i4.l`, and `q4.c`.
- Removes obsolete `16.5.x` hook branches to avoid stale diagnostics after system recorder updates.
- Adds recorder and MediaCodec diagnostics for LSPosed log analysis.
- Keeps LSPosed legacy Xposed API compatibility.

## Tested Target

- Device: OnePlus Ace 3 Pro
- Target package: `com.oplus.screenrecorder`
- Tested screen recorder version: `16.7.2`
- Previously adapted screen recorder versions: `16.5.12`, `16.5.10`, `16.4.10`
- Module package: `io.github.nanguage.audiocaptureunlock`
- Tested LSPosed scope: `com.oplus.screenrecorder`

Other OnePlus/OPPO/realme devices may need extra adaptation because class names and recorder settings can differ between ROM builds.

## Install

1. Install the APK from GitHub Releases.
2. Enable the module in LSPosed.
3. Scope it to `com.oplus.screenrecorder`.
4. Open the enhancer app from the launcher or LSPosed launch button.
5. Pick bitrate and mode, then tap Save.
6. Force stop the system screen recorder or reboot the phone.
7. Open the system screen recorder panel and start recording.

Use the versioned APK for manual testing:

```text
OnePlus-Ace3Pro-ScreenRecorderEnhancer-v2.0.14.apk
```

## Notes

- Fresh install default: `24 Mbps + Auto`.
- `30 Mbps` and `50 Mbps` can create very large files.
- HEVC/H.265 is recommended when the system recorder supports it.
- `CBR` and `VBR` are requested through `MediaFormat`; final behavior still depends on the device encoder.
- This module only changes the built-in recorder video parameters. It does not bypass app account systems, app risk control, or anti-abuse checks.

## Build

```powershell
.\gradlew.bat :app:assembleRelease
```

The debug-key-signed release build is generated at:

```text
app/build/outputs/apk/release/app-release.apk
```

## 中文说明

这是一个用于增强一加 Ace 3 Pro 系统自带录屏的 LSPosed 模块。

这个项目强依赖具体机型和 ROM，目前只在一加 Ace 3 Pro 的 `com.oplus.screenrecorder` 上测试。当前版本重点适配官方系统录屏更新后的 `16.7.2`。

## 功能

- 强制系统自带录屏优先使用设备原生录制分辨率。
- 将码率档位替换为 `16 / 20 / 24 / 30 / 50 Mbps`。
- 增加一个可打开的配置界面，用于选择码率和编码模式。
- 支持 `Auto / CBR / VBR` 三种模式。
- 使用模块本地配置、`Android/media` 标记文件和只读 Provider，让 hook 读取设置，不再需要 `WRITE_SETTINGS` 权限。
- 在录屏配置对象创建前写入码率，并在 `MediaCodec.configure` 前再次写入最终码率。
- 适配新版系统录屏 `16.7.2` 的混淆类：`e4.h`、`e4.b`、`i4.o`、`i4.e`、`i4.l`、`q4.c`。
- 移除过时的 `16.5.x` hook 分支，避免系统录屏更新后日志仍落到旧诊断路径。
- 增加录屏器和 MediaCodec 诊断日志，方便通过 LSPosed 日志定位问题。
- 保持 LSPosed Legacy Xposed API 兼容。

## 已测试范围

- 设备：一加 Ace 3 Pro
- 目标包名：`com.oplus.screenrecorder`
- 已测试系统录屏版本：`16.7.2`
- 曾适配系统录屏版本：`16.5.12`、`16.5.10`、`16.4.10`
- 模块包名：`io.github.nanguage.audiocaptureunlock`
- 已测试 LSPosed 作用域：`com.oplus.screenrecorder`

其他一加、OPPO、realme 机型可能需要额外适配，因为不同 ROM 版本里的录屏类名和设置项可能不一样。

## 安装使用

1. 从 GitHub Releases 下载并安装 APK。
2. 在 LSPosed 中启用模块。
3. 作用域选择 `com.oplus.screenrecorder`。
4. 从桌面图标或 LSPosed 启动按钮打开增强器。
5. 选择码率和模式，然后点击 Save。
6. 强行停止系统录屏，或重启手机。
7. 打开系统录屏面板并开始录制。

手动测试建议使用带版本号的 APK：

```text
OnePlus-Ace3Pro-ScreenRecorderEnhancer-v2.0.14.apk
```

## 注意

- 新安装默认值是 `24 Mbps + Auto`。
- `30 Mbps` 和 `50 Mbps` 会明显增大文件体积。
- 如果系统录屏支持 HEVC/H.265，建议优先使用。
- `CBR / VBR` 会写入 `MediaFormat`，但最终编码行为仍取决于设备编码器。
- 本模块只修改系统自带录屏的视频参数，不处理账号风控、应用检测或反滥用问题。
