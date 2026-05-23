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
