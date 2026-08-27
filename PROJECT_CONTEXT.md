# Project Handoff Context

## Purpose

This repository contains an LSPosed Legacy Xposed module that enhances the OnePlus Ace 3 Pro built-in screen recorder. The module targets only `com.oplus.screenrecorder` and is intended to keep the system recorder usable while exposing the phone's native recording size and practical bitrate choices.

It does not change third-party application audio restrictions, account protections, risk controls, or anti-abuse checks.

## Current Baseline

- Repository: `https://github.com/knowtheplanet/OnePlus-Ace3Pro-ScreenRecorderEnhancer`
- Current module release: `v2.0.14`
- Module package: `io.github.nanguage.audiocaptureunlock`
- Tested device: OnePlus Ace 3 Pro (`PJX110`)
- Target package: `com.oplus.screenrecorder`
- Target recorder version: `16.7.2` (`versionCode 160007002`)
- LSPosed scope: `com.oplus.screenrecorder` only
- API style: rovo89 Legacy Xposed API, compatible with the user's LSPosed 2.x setup. It is not a libxposed API 100 module.

## User-Facing Behavior

- Native screen-size option: on the current test phone it records at `1264x2780`.
- Bitrate choices: `16`, `20`, `24`, `30`, and `50 Mbps`.
- Mode choices: `Auto/default`, `CBR`, and `VBR`.
- Default after reset: `24 Mbps + Auto/default`.
- The mode is a request written to `MediaFormat`; the device encoder is authoritative and may normalize or reject CBR/VBR internally.
- A known-good test setting is `30 Mbps + Auto/default`, with the system recorder set to 60 fps. Recorded output was HEVC, `1264x2780`, about `30.13 Mbps`, and about `61.8 fps`.

## Current 16.7.2 Hook Map

The recorder's obfuscated names changed during system updates. Do not restore old hook branches unless the installed APK proves they are required.

| Function | 16.7.2 target |
| --- | --- |
| Resolution support gate | `q4.c.a` |
| Resolution and bitrate tuple providers | `e4.b.b`, `e4.b.d`, return type `u7.n` |
| Selected resolution tuple | `com.oplus.screenrecorder.setting.l0.e`, return type `u7.n` |
| MultiRecorder | `e4.h` |
| Video config builder | `e4.h.w(int, int, int, RectF)` |
| Video recorder init | `e4.h.L()` |
| Recording start | `e4.h.c0(r4.a)` |
| Final format | `i4.o.d()` |
| Codec-name field | `i4.o.f9573i` |
| Dynamic recorder config field | `i4.e.f9488b` |
| Fixed recorder config field | `i4.l.f9542c` |

Removed obsolete 16.5.x points include `e4.f`, `e4.f.r`, `e4.f.P`, `e4.f.E`, `t7.n`, and the earlier 16.4.x class family. Keeping them would only create stale logs and risks hooking unrelated code after an OTA update.

## Configuration Flow

`MainActivity` saves the chosen bitrate/mode in module preferences and compatibility marker channels. `MainHook` reads the current selection while `com.oplus.screenrecorder` starts.

At runtime it forces the native-size tuple and bitrate tuple, writes the bitrate during the recorder's video-config construction, then writes it again immediately before `MediaCodec.configure`. The second write makes the final encoder configuration resilient to the recorder internally changing its HEVC bitrate.

## Source Layout

- Main hook: `app/src/main/java/io/github/nanguage/audiocaptureunlock/MainHook.java`
- Settings UI: `app/src/main/java/io/github/nanguage/audiocaptureunlock/MainActivity.java`
- Configuration provider: `app/src/main/java/io/github/nanguage/audiocaptureunlock/ConfigProvider.java`
- App version: `app/build.gradle.kts`
- User documentation: `README.md`
- Release history: `RELEASE_NOTES.md`
- Decompile workspace (not committed): `C:\Users\liush\.gemini\antigravity\scratch\fanbianyi`

## Update Procedure After a Recorder OTA

1. Connect the phone with USB debugging and check `adb devices -l`.
2. Inspect the active package with `adb shell dumpsys package com.oplus.screenrecorder` and record version, versionCode, and data APK path.
3. Pull the active `/data/app/.../base.apk` to `fanbianyi`, never to Downloads.
4. Decompile it with JADX into a versioned `fanbianyi` directory. JADX may report around 23 decompilation errors; this is normal here, and the recorder sources remain usable.
5. Search the decompiled sources for `MultiRecorder`, `buildVideoConfig`, `initVideoRecorder`, `startRecord`, `VideoRecorderConfig`, and `recording_settings_custom_bit_rate_level`.
6. Update `MainHook.java` only after verifying the new classes, method signatures, tuple type, and field names. Do not guess from an older build.
7. Bump versionCode and versionName, update README, release notes, and this file.
8. Build, install with `adb install -r`, force-stop `com.oplus.screenrecorder`, then test a short recording.
9. Verify output using `ffprobe`, inspect LSPosed logs, commit/push main, tag a version, and create a GitHub Release with the APK asset.

## Build, Install, and Verify

```powershell
cd "C:\Users\liush\.gemini\antigravity\scratch\一加ace3系统自带录屏增强-github"
.\gradlew.bat :app:assembleRelease
```

The local-only `local.properties` must point to the Android SDK. It is ignored by Git.

```powershell
adb install -r release\OnePlus-Ace3Pro-ScreenRecorderEnhancer-v2.0.14.apk
adb shell am force-stop com.oplus.screenrecorder
```

```powershell
ffprobe -v error -show_entries format=duration,bit_rate,size -show_entries stream=index,codec_type,codec_name,width,height,avg_frame_rate,bit_rate,nb_frames,duration -of default=noprint_wrappers=1 "<video.mp4>"
```

## Delivery and GitHub Policy

- Source stays on the `main` branch.
- Each stable version gets a Git tag and GitHub Release with a signed APK asset.
- Build folders, decompiled APKs, logs, `release/`, and `local.properties` remain outside Git as configured by `.gitignore`.
- Do not create a new repository for ordinary recorder updates; continue this repository and release line.
- A future Codex task is not an automatic background updater. Give it this file, connect the device or provide the new APK/logs, and explicitly request the update workflow. It can then perform the full inspect, patch, build, install, test, commit, and release sequence.

## Test Evidence to Request

For a problem report, collect one LSPosed exported log plus one short MP4 named with the selected bitrate/mode. The most useful log lines contain `[HookXitong]`, `e4.h`, `i4.o.d`, `MediaCodec.configure`, `initVideoRecorder`, `startRecord`, `failed`, or `onError`.
