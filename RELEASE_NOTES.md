# v2.0.14

## English

- Added support for Oplus Screen Recorder `16.7.2` on OnePlus Ace 3 Pro.
- Replaced the obsolete `16.5.x` MultiRecorder hook `e4.f` with the current `e4.h` chain.
- Updated the video builder from `e4.f.r` to `e4.h.w`, start/init entries to `c0` and `L`, and the final codec/config field names to their `16.7.2` equivalents.
- Updated the resolution/bitrate tuple type from `t7.n` to `u7.n`.
- Preserves native-resolution selection, `16 / 20 / 24 / 30 / 50 Mbps`, Auto/CBR/VBR requests, and MediaCodec diagnostics.

## 中文

- 适配一加 Ace 3 Pro 的 Oplus 系统录屏 `16.7.2`。
- 将已失效的 `16.5.x` MultiRecorder hook `e4.f` 替换为当前的 `e4.h` 调用链。
- 视频配置构建点从 `e4.f.r` 更新到 `e4.h.w`，启动/初始化点更新为 `c0` 与 `L`，最终编码器和配置字段同步到 `16.7.2`。
- 分辨率/码率三元组类型从 `t7.n` 更新为 `u7.n`。
- 保留原生分辨率、`16 / 20 / 24 / 30 / 50 Mbps`、Auto/CBR/VBR 请求和 MediaCodec 诊断。

# v2.0.13

English

- Added support for the official Oplus Screen Recorder `16.5.12` update on OnePlus Ace 3 Pro.
- Updated the active hook points to the current obfuscated recorder path: `e4.f`, `e4.b`, `i4.o`, `i4.e`, `i4.l`, and `q4.c`.
- Updated shifted `16.5.12` field names, including `i4.o.f9486i`, `e4.f.f8706q`, `e4.f.f8702m`, and `e4.f.f8703n`.
- Removed obsolete `16.4.x` hook registrations (`q3.*`, `u3.*`, and old `c4.*` branches) to keep runtime logs clean and avoid stale diagnostics.
- Replaced the old mixed-class 2K detection fallback with real display metrics, so resolution index selection no longer depends on removed `q4.u.r` / `c4.u.r` helpers.
- Updates the in-app version text to `v2.0.13`.

中文

- 适配一加 Ace 3 Pro 官方系统录屏 `16.5.12` 更新。
- 将当前 hook 点收敛到新版混淆录屏路径：`e4.f`、`e4.b`、`i4.o`、`i4.e`、`i4.l`、`q4.c`。
- 更新 `16.5.12` 漂移后的字段名，包括 `i4.o.f9486i`、`e4.f.f8706q`、`e4.f.f8702m`、`e4.f.f8703n`。
- 删除过时的 `16.4.x` hook 注册（`q3.*`、`u3.*` 和旧 `c4.*` 分支），避免日志继续落到旧诊断路径。
- 用真实屏幕尺寸替代旧混淆类 2K 检测回退，不再依赖已移除的 `q4.u.r` / `c4.u.r`。
- 更新 App 内显示版本为 `v2.0.13`。

# v2.0.12

English

- Added support for the official Oplus Screen Recorder `16.5.10` update on OnePlus Ace 3 Pro.
- Added new hook points for the updated obfuscated recorder classes: `e4.f`, `e4.b`, `i4.o`, `i4.e`, `i4.l`, and `q4.c`.
- Kept legacy hook points for older `16.4.10` builds where possible.
- Fixed the selected-resolution tuple type for the updated recorder path by using `t7.n` on `16.5.10` and keeping `d7.n` for older paths.
- Re-applies bitrate at both recorder config creation and final `MediaCodec.configure`.
- Keeps the local config screen, Android/media marker files, and read-only provider config channel.
- Updates the in-app version text to `v2.0.12`.

中文

- 适配一加 Ace 3 Pro 官方系统录屏 `16.5.10` 更新。
- 新增新版混淆录屏类的 hook 点：`e4.f`、`e4.b`、`i4.o`、`i4.e`、`i4.l`、`q4.c`。
- 尽量保留旧版 `16.4.10` 的 hook 点兼容。
- 修复新版录屏路径里的分辨率三元组类型，新版使用 `t7.n`，旧路径保留 `d7.n`。
- 在录屏配置创建阶段和最终 `MediaCodec.configure` 阶段都重新写入码率。
- 保留本地配置界面、`Android/media` 标记文件和只读 Provider 配置通道。
- 更新 App 内显示版本为 `v2.0.12`。

# v2.0.11

English

- Fixed recorder constructor diagnostics by hooking all constructors for `u3.e` and `u3.l`.
- No bitrate behavior change in this build.

中文

- 修复录屏构造器诊断，改为 hook `u3.e` 和 `u3.l` 的所有构造器。
- 这个版本不改码率行为，只增强可诊断性。

# v2.0.10

English

- Added deeper recorder diagnostics at `q3.e.K`, `q3.e.A`, `u3.e/u3.l` constructors, and `MediaFormat` writes.
- No bitrate behavior change in this build.

中文

- 增加更深一层的录屏诊断点，覆盖 `q3.e.K`、`q3.e.A`、`u3.e/u3.l` 构造器和 `MediaFormat` 写入。
- 这个版本不改码率行为，只增强可诊断性。

# v2.0.9

English

- Added codec lifecycle diagnostics for recorder selection, MediaCodec creation, configure, start, and output surface setup.

中文

- 新增编码器生命周期诊断日志，覆盖录屏器选择、MediaCodec 创建、configure、start 和输出 surface 创建。

# v2.0.8

English

- Reverted the CBR AVC detour. CBR keeps the recorder native codec path while still requesting bitrate mode.

中文

- 回滚 CBR 强制切到 AVC 的做法。CBR 重新使用录屏原生编码路径，同时仍然请求 bitrate mode。

# v2.0.7

English

- Added verbose final-format logs for `u3.o.d` and `MediaCodec.configure`.

中文

- 为 `u3.o.d` 和 `MediaCodec.configure` 增加更详细的最终格式日志。

# v2.0.6

English

- Experimented with preferring `video/avc` when CBR is selected.

中文

- 尝试在选择 CBR 时优先使用 `video/avc`。

# v2.0.5

English

- Writes `CBR` / `VBR` directly into the encoder `MediaFormat`.

中文

- 将 `CBR / VBR` 直接写入编码器 `MediaFormat`。

# v2.0.4

English

- Added Android/media marker files such as `config_b2_m2.marker`.
- The hook can detect bitrate/mode from marker filenames.

中文

- 新增 `config_b2_m2.marker` 这类 Android/media 标记文件。
- hook 可以通过标记文件名判断码率和模式。

# v2.0.3

English

- Added an Android/media config file fallback at `Android/media/io.github.nanguage.audiocaptureunlock/screen_recorder_enhancer.properties`.

中文

- 新增外部配置文件兜底路径：`Android/media/io.github.nanguage.audiocaptureunlock/screen_recorder_enhancer.properties`。

# v2.0.2

English

- Added an exported read-only `ConfigProvider` for bitrate and bitrate-mode settings.
- Added clearer runtime logs for active bitrate index, bitrate value, and mode.

中文

- 新增只读 `ConfigProvider`，用于向系统录屏进程提供码率和编码模式配置。
- 增加当前码率档位、实际码率和模式的运行日志。

# v2.0.1

English

- Fixed the config screen crash on ColorOS/Android 16 when writing restricted `Settings.System` keys.
- The config screen now stores bitrate and mode in module preferences.

中文

- 修复 ColorOS/Android 16 上写入受限 `Settings.System` key 导致配置页崩溃的问题。
- 配置页改为保存到模块本地偏好设置。

# v2.0

English

- Added a small config screen for bitrate and bitrate mode.
- Added `Auto`, `CBR`, and `VBR` mode selection.
- Changed the default preset to `24 Mbps + Auto`.

中文

- 新增本地配置页，用于选择码率和编码模式。
- 新增 `Auto / CBR / VBR` 模式选择。
- 默认预设改为 `24 Mbps + Auto`。

# v1.0

English

- Initial public release.
- Adds native-resolution recording support for the OnePlus Ace 3 Pro system screen recorder.
- Adds bitrate choices: `16 / 20 / 24 / 30 / 50 Mbps`.
- Keeps LSPosed legacy Xposed API compatibility.

中文

- 首个公开版本。
- 为一加 Ace 3 Pro 系统自带录屏增加原生分辨率录制支持。
- 增加码率档位：`16 / 20 / 24 / 30 / 50 Mbps`。
- 保持 LSPosed Legacy Xposed API 兼容。
