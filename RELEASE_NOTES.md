# v2.0

English

- Added a small config screen for bitrate and bitrate mode.
- Added `Auto`, `CBR`, and `VBR` mode selection.
- Changed the default preset to `24 Mbps + Auto`.
- Removed the extra `60 Mbps` slot from the bitrate list.
- Kept the native-resolution override and final bitrate rewrite.

中文

- 新增一个本机配置页，用于选择码率和编码模式。
- 新增 `Auto / CBR / VBR` 模式选择。
- 默认预设改为 `24 Mbps + Auto`。
- 移除码率列表里多余的 `60 Mbps` 档位。
- 保留原生分辨率覆盖和最终码率写入逻辑。

# v1.0

English

- Initial public release.
- Adds native-resolution recording support for the OnePlus Ace 3 Pro system screen recorder.
- Adds bitrate choices: `16 / 20 / 24 / 30 / 50 Mbps`.
- Forces the final video encoder bitrate before `MediaCodec.configure`.
- Keeps LSPosed legacy Xposed API compatibility.

中文

- 首个公开版本。
- 为一加 Ace 3 Pro 系统自带录屏增加原生分辨率录制支持。
- 增加码率档位：`16 / 20 / 24 / 30 / 50 Mbps`。
- 在 `MediaCodec.configure` 前写入最终视频码率。
- 保持 LSPosed Legacy Xposed API 兼容。
