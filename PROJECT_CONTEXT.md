# Project Context

## Current Goal

Enhance the OnePlus Ace 3 Pro built-in screen recorder through LSPosed hooks.

## Current State

- GitHub repo: `knowtheplanet/OnePlus-Ace3Pro-ScreenRecorderEnhancer`
- Latest release: `v2.0.13`
- Latest APK:
  - `release/OnePlus-Ace3Pro-ScreenRecorderEnhancer-v2.0.13.apk`
  - `release/OnePlus-Ace3Pro-ScreenRecorderEnhancer-latest.apk`
- Installed on phone:
  - module package: `io.github.nanguage.audiocaptureunlock`
  - version: `2.0.13`
- Target recorder version on device:
  - `com.oplus.screenrecorder`
  - `16.5.12`

## What Was Fixed

- Removed obsolete `16.4.x` hook branches.
- Updated hook points for current recorder classes:
  - `e4.f`
  - `e4.b`
  - `i4.o`
  - `i4.e`
  - `i4.l`
  - `q4.c`
- Updated shifted fields:
  - `i4.o.f9486i`
  - `e4.f.f8706q`
  - `e4.f.f8702m`
  - `e4.f.f8703n`
- Replaced old 2K detection fallback with real display metrics.

## Important Paths

- Source repo:
  - `C:\Users\liush\.gemini\antigravity\scratch\一加ace3系统自带录屏增强-github`
- Decompiled recorder source:
  - `C:\Users\liush\.gemini\antigravity\scratch\fanbianyi\OplusScreenRecorder_16.5.12_jadx`

## Build / Install

- Build command:
  - `.\gradlew.bat :app:assembleRelease`
- SDK config:
  - `local.properties` is local-only and points to:
    - `C:\Users\liush\AppData\Local\Android\Sdk`
- Install command:
  - `adb install -r release/OnePlus-Ace3Pro-ScreenRecorderEnhancer-v2.0.13.apk`

## Testing Notes

- Current user-reported good path:
  - app mode: `30 Mbps`
  - mode: `Auto/default`
  - system recorder setting: `60 fps`
- Verified output from test video:
  - resolution: `1264x2780`
  - video codec: `hevc`
  - video bitrate: `30.13 Mbps`
  - audio bitrate: `128 kbps`
  - total bitrate: `30.25 Mbps`
  - duration: `56.98 s`
  - average frame rate: about `61.77 fps`

## Continuation Advice

- For more work on this project, keep using `v2.0.13` as the baseline.
- If the recorder updates again, re-check:
  - `e4.f`
  - `i4.o`
  - `i4.e`
  - `i4.l`
  - `q4.c`
  - `e4.b`
- Keep future logs focused on:
  - hook entry/exit
  - final `MediaFormat`
  - `MediaCodec.configure`
  - actual recorder class fields

