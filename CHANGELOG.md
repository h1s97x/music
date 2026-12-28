# Changelog

All notable changes to ZenKit Music will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

## MVP — 0.1.0

### Added

- 新建 Android 原生工程（包名 `com.zenkit.music`，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2 / Compose + Material 3，minSdk 26，targetSdk 36），对齐 ZenKit 工具套件工程结构并接入 `zenkit-common` 共享形状。
- 纯 Kotlin `domain` 层：
  - 曲库模型与 `TrackFactory`：空值、空白、MediaStore 字面量 `<unknown>` 统一归一为中文占位（未知歌曲 / 未知歌手 / 未知专辑 / 未知文件夹），标题缺失时依次回退文件名。
  - `LibraryOrganizer`：按专辑 ID / 专辑名 + 歌手 / 歌手（忽略大小写）/ 文件夹分组，中文 `Collator` 拼音排序，曲目号优先排序，主歌手统计，缺失专辑 ID 使用负的合成 ID。
  - `LibrarySearch`：空格分词、大小写无关、多字段（歌名 / 歌手 / 专辑 / 文件名 / 文件夹）多关键词 AND 匹配。
  - `TrackSorter`：标题 / 歌手 / 专辑 / 时长 / 添加日期 / 文件夹 6 种排序键与升降序。
  - `PlaybackQueue`：顺序与随机排列、`OFF → ALL → ONE` 循环三态、手动切歌与自动结束区分（单曲循环仅自动生效）、上一首 / 下一首 / 跳转、即将播放列表、损坏状态修复。
  - `PlaybackStateCodec`：带版本号（`music-playback-v1`）的文本快照，支持转义、校验、损坏时返回空或修复顺序与游标。
  - `PlaybackUiState`、`TimeFormat`、`TrackText`、`AudioPermissionRules`。
- 数据层：`MediaStoreAudioSource`（API 29+ 读取相对路径、旧版兼容、安全异常降级为空）、`MusicRepository`、`PlaybackPreferences`。
- 播放内核：Media3 1.11.2 ExoPlayer + `MediaSessionService` 前台服务；`ForwardingPlayer` 接管切歌 / 循环 / 随机，`PlaybackQueue` 作为唯一顺序来源；通知栏媒体控制、音频焦点、耳机拔出自动暂停；退出时保存队列与进度，重新打开恢复为暂停态。
- 界面：ColorOS 风格浅色卡片与深色模式；首页四页签（歌曲 / 专辑 / 歌手 / 文件夹）；搜索与排序弹窗；专辑两列网格、歌手 / 文件夹列表与各详情页「播放全部」；迷你播放条；全屏正在播放页（封面、标题、歌手 · 专辑、进度拖动、随机、循环、队列）；队列底部弹层；权限引导、空曲库、无结果、扫描中状态；自绘 Canvas 图标。
- 权限：Android 13+ `READ_MEDIA_AUDIO`，旧版 `READ_EXTERNAL_STORAGE`（`maxSdkVersion=32`），`POST_NOTIFICATIONS`；回到前台自动同步授权状态，可跳转系统设置。**不申请 `INTERNET` 权限。**
- 接入 ZenKit v1 统一图标（key = `music`）：自适应图标前景 / 背景层、`mipmap-anydpi-v26/ic_launcher.xml` / `ic_launcher_round.xml`、旧版回退 PNG，`AndroidManifest` 指向 `@mipmap/ic_launcher`。
- 单元测试：8 个测试类共 96 个 JVM 测试（Track、LibraryOrganizer、LibrarySearch、TrackSorter、PlaybackQueue、PlaybackStateCodec、PlaybackUiState、Formatters），全部通过。
- 文档：`README.md`、`docs/EXECUTION_PLAN.md`、`CHANGELOG.md`。
