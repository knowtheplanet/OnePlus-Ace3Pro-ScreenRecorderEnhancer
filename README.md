# OnePlus Ace 3 Pro Screen Recorder Enhancer

English | [中文](#中文说明)

An LSPosed module for enhancing the built-in ColorOS/OxygenOS screen recorder on the OnePlus Ace 3 Pro. Version `v1.0` focuses on native-resolution recording and practical bitrate options.

## Features

- Forces the built-in screen recorder to use the device native recording size when available.
- Replaces the bitrate options with `16 / 20 / 24 / 30 / 50 Mbps`.
- Rewrites the final video encoder bitrate before `MediaCodec.configure`.
- Keeps LSPosed legacy Xposed API compatibility.

## Target

- Tested target package: `com.oplus.screenrecorder`
- Tested device: OnePlus Ace 3 Pro / ColorOS-based system
- Module package: `io.github.nanguage.audiocaptureunlock`

This project is device and ROM specific. It was only confirmed to work on the OnePlus Ace 3 Pro under LSPosed.

## Install

1. Install the APK from the GitHub Release.
2. Enable the module in LSPosed.
3. Scope it to `com.oplus.screenrecorder`.
4. Force stop the screen recorder or reboot the phone.
5. Open the system screen recorder settings and choose the desired resolution and bitrate.

## Notes

- `30 Mbps` and `50 Mbps` can create very large files.
- HEVC/H.265 output is recommended when the system recorder supports it.
- This module only changes the system recorder behavior. It does not bypass app account systems or anti-abuse checks.

## Build

```powershell
.\gradlew.bat :app:assembleRelease
```

The release APK will be generated under:

```text
app/build/outputs/apk/release/app-release.apk
```

## 中文说明

这是一个用于增强一加 Ace 3 Pro / ColorOS 系统自带录屏的 LSPosed 模块。`v1.0` 主要目标是让系统录屏使用更高的原生分辨率，并提供更实用的码率档位。

## 功能

- 强制系统录屏优先使用设备原生录制尺寸。
- 将码率档位调整为 `16 / 20 / 24 / 30 / 50 Mbps`。
- 在 `MediaCodec.configure` 前再次写入最终视频码率，尽量确保参数生效。
- 保持 LSPosed Legacy Xposed API 兼容。

## 适用范围

- 目标包名：`com.oplus.screenrecorder`
- 已测试设备：一加 Ace 3 Pro / ColorOS 系统
- 模块包名：`io.github.nanguage.audiocaptureunlock`

这是一个针对具体设备和 ROM 的模块，仅在一加 Ace 3 Pro 上确认过 LSP 测试成功，其他机型和系统版本可能需要额外适配。

## 安装使用

1. 从 GitHub Release 下载并安装 APK。
2. 在 LSPosed 中启用模块。
3. 作用域勾选 `com.oplus.screenrecorder`。
4. 强行停止系统录屏或重启手机。
5. 打开系统录屏设置，选择需要的分辨率和码率。

## 注意

- `30 Mbps` 和 `50 Mbps` 会明显增大文件体积。
- 如果系统录屏支持 HEVC/H.265，建议优先使用。
- 本模块只调整系统录屏参数，不处理账号、风控或应用检测问题。
