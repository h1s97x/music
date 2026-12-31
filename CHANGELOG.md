# Changelog

All notable changes to Music will be documented in this file.

The format is based on Keep a Changelog.

## [0.0.4] - 2027-01-01

### 新增

- CI 与覆盖率门禁：`.cnb.yml` 中 `main.push` 的 `build-and-test` 与新增的 `pull_request` 作业 `pull-request-check` 统一运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`；PR 作业不引用密钥、不同步 GitHub，`sync-to-github` 仍只在推送 `main` 时执行。
- Kover 覆盖率验证：`app/build.gradle.kts` 为 `debug` 变体配置行覆盖率门槛 `minBound(13)`（当前基线 17.33%，1122 / 6474 行，留约 4.3 个百分点余量），低于门槛时 `koverVerifyDebug` 失败。
- 文档：README 新增「CI 与覆盖率」章节，`docs/ENGINEERING.md` 同步 CI、本地基线与 Kover 覆盖率数据（29 个测试类 300 项单测；行 17.33%、指令 14.26%、分支 24.51%、方法 25.47%、类 30.57%）。

### 变更

- 版本号升至 `0.0.4`（`VERSION_NAME=0.0.4`，`VERSION_CODE=4`），只改 `gradle.properties`，包名与 `zenkitCommon` 依赖未动。

## [0.0.3] - 2026-12-31

### 新增

- 多队列：当前播放队列可保存为命名队列（最多 10 条，名字最长 40 字，自动折叠空白），队列弹层新增「保存队列」入口与已保存队列芯片，支持一键切换 / 恢复与删除；切换后保持当前播放 / 暂停状态，睡眠定时与均衡器设置不受影响（`domain/playback/SavedQueue` 的 `QueueLibrary` / `QueueLibraryCodec` 纯逻辑 + `data/QueueLibraryStore` 持久化，`QueueLibraryTest` 18 项单测）。
- 本地无缝播放：ExoPlayer 播放列表改为按播放顺序排列（物理索引 == 队列游标），由播放器原生衔接切歌，消除曲目间停顿；随机 + 列表循环播完一轮后自动重排后续曲目（`PlaybackQueue.reshuffleUpcoming`）。
- 单元测试合计 29 个测试类 300 个 JVM 测试，全部通过（新增 `QueueOrderSyncTest` 9 项、`QueueLibraryTest` 18 项，`PlaybackQueueTest` 新增 4 项）。

### 变更

- 版本号升至 `0.0.3`（`VERSION_NAME=0.0.3`，`VERSION_CODE=3`），只改 `gradle.properties`，包名与 `zenkitCommon` 依赖未动。
- 重构切歌逻辑：播放 / 跳播 / 队列重排 / 移除统一经服务命令处理，重排通过 `QueueOrderSync` 计算最小移动并镜像到播放器（`QueueOrderSyncTest` 9 项单测覆盖随机排列还原）；「播完当前曲目」睡眠定时改为仅在该模式选择时临时启用曲末暂停并强制不循环，其余时间保持无缝衔接，二者不再冲突。
- 队列快照按自然顺序还原曲目列表，保存 / 恢复 / 切换共用同一安装路径，冷启动恢复仍保持暂停。

## [0.0.2] - 2026-12-30

### 新增

- 播放页 2.0：背景改为封面取色渐变（Palette 提取，`domain/format/BackdropTones` 纯逻辑 + 6 项单测），Android 12 及以上且内存充足时叠加轻模糊，低内存与旧系统降级为纯渐变；点封面或歌词按钮切换歌词；在播放页上滑拉出播放队列。
- 睡眠定时：最后 10 秒音量线性渐弱后暂停，定时结束或取消后恢复满音量（`domain/playback/SleepTimerFade` 纯逻辑 + 6 项单测）。
- 歌词：支持通过系统文件选择器导入 `.lrc` 到应用私有目录 `lyrics/<mediaId>.lrc`（旧版偏好设置中的歌词自动迁移），解码兼容 UTF-8 / UTF-8 BOM / GB18030 / UTF-16；新增内嵌 ID3v2 USLT 歌词读取；手动滚动后暂停自动跟随 3 秒（`LyricsText` / `Id3Lyrics` / `LyricsFileStore` 共 22 项单测）。
- 歌单 / 收藏 / 最近播放：改由 Room 存储并支持曲目排序，首页新增「收藏」「最近」页签，文件失效的记录置灰保留（`PlaylistMigrationTest` 10 项单测）。
- 播放队列管理：队列弹层按当前播放顺序展示全部曲目，支持上移 / 下移调整顺序、移除单项、点击跳播与空队列提示；移除当前曲目后自动切到下一首并在播放状态下继续播放（`PlaybackQueue` 新增 move / removeAt 与 9 项单测）。
- 睡眠定时：5 / 10 / 15 / 30 / 60 分钟与「播完当前曲目」两种模式，正在播放页新增定时入口与剩余时间提示。
- 均衡器：五段增益曲线与控制曲线插值、原声 / 流行 / 摇滚 / 爵士 / 古典预设与自定义调节，配置持久化，依赖系统均衡器。
- 歌词：LRC 解析（时间标签、offset、增强词标签、纯文本回退）与导入 / 移除，自动识别同名 `.lrc`，正在播放页歌词面板同步滚动高亮与点击跳转（12 项单测）。
- 自定义封面：从相册选图压缩保存到应用私有目录并支持恢复默认，封面缓存失效重载，正在播放页新增更换封面入口（3 项单测）。
- 桌面小部件：显示当前曲目 / 歌手 / 封面 / 进度条与时间，新增上一首按钮，支持上一首、播放暂停与下一首，点击打开应用；播放进度由服务每秒刷新（`WidgetProgress` 4 项单测）。
- 多语言：新增英语、繁体中文、日语、韩语字符串资源（`values-en` / `values-zh-rTW` / `values-ja` / `values-ko`），覆盖界面、通知与小部件文案；新增 `StringResourcesTest` 校验各语言 key 对齐、占位符一致与无空值（3 项单测）。
- 排序方式记忆：歌曲页签选择的排序键与升降序持久化，重启应用后保持。
- 单元测试合计 27 个测试类 269 个 JVM 测试，全部通过。

### 变更

- 版本号升至 `0.0.2`（`VERSION_NAME=0.0.2`，`VERSION_CODE=2`），只改 `gradle.properties`，包名与 `zenkitCommon` 依赖未动。
- 桌面小部件仅在可见内容（曲目、歌手、封面、播放状态、秒级进度、深色模式）变化时重绘，移除小部件时清理缓存；最小高度调整为 104dp 以容纳进度行与上一首按钮。
- 专辑 / 歌手 / 文件夹详情摘要改用字符串资源，随系统语言切换。
- 更换封面流程适配进程重建：待处理的相册选择可随界面状态恢复，封面写入改为临时文件原子替换。

### 修复

- 均衡器：频率标签按十分位舍入（2.95 kHz 正确显示为 3 kHz）；损坏的自定义曲线回退为原声预设，不再显示空的自定义曲线。
- 歌词：截断超长歌词时不再拆断 Unicode 代理对；移除自定义歌词后重新加载同目录同名 `.lrc` 文件。
- 曲目标题：文件名仅由扩展名组成（如 `.mp3`）或点号开头时，不再回退为空标题。
- 播放：服务绑定失败时取消等待中的播放命令，不再挂起或泄漏协程。
- 歌单：创建歌单拒绝重复或空白的标识，避免同 id 歌单互相覆盖。

## [0.0.1] - 2026-12-29

### 变更

- 套件统一发布：版本号统一为 `0.0.1`（`VERSION_NAME=0.0.1`，`VERSION_CODE=1`），与 ZenKit 其余 App 对齐。
- 包名 / `applicationId` 未改动，功能与代码逻辑无变更。

## 0.2.0 — 视觉与动效升级（对标 ColorOS 17，功能范围不变）

### Added

- `domain/format/ArtworkTones`：按专辑 ID / 名称稳定选择封面占位渐变色，并新增 4 个单元测试（合计 100 个）。
- `ui/components/Motion.kt`：按压反馈与触感（`pressClickable` 弹簧缩放 0.90–0.985 + 水波纹 + 轻触感）、列表错峰入场（`staggeredAppear`，28ms 步进 / 320ms 淡入上移）、流光（`ShimmerOverlay`）、动态均衡器柱（`EqualizerBars`）、播放 / 暂停动效图标（`AnimatedPlayPauseGlyph`）、骨架块（`SkeletonBlock`）。
- 正在播放页：模糊 + 压暗的封面背景（`NowPlayingBackdrop`，Android 12+ 使用真实模糊，低版本降级为半透明封面）、封面与曲目信息随切歌交叉淡入、大号播放键、随机 / 循环开关颜色渐变动画。
- 曲库页：页签胶囊指示器、错峰入场列表、排序 / 队列改为带拖拽把手的底部弹层、扫描中骨架屏、空曲库 / 无结果 / 未授权状态重绘。

### Changed

- 主题：完整色板与设计令牌（卡片 24dp / 大卡片 28dp / 行 20dp / 胶囊 50%，发丝描边、选中描边、页签轨道、顶部渐隐底色、迷你播放条阴影、占位色调），完整字体层级（30sp 标题到 10sp 标签），等宽数字。
- 自绘图标：统一描边权重，播放三角改为填充 + 描边以保持与其它图标一致的视觉重量；文件夹图标复用同一描边。
- 专辑封面：加载状态机（流光占位 → 淡入 240ms → 缺失占位），避免封面加载瞬间的闪白。
- 页面转场：专辑 / 歌手 / 文件夹详情横向推进 / 退回；迷你播放条滑入滑出；正在播放页自底部滑入滑出。
- 迷你播放条：新增实时进度条与按压反馈，切歌时曲目信息交叉淡入。

### Fixed

- 进度条拖动时滑块与时间被 250ms 轮询回弹：`seekTo` 先乐观更新当前位置再下发控制器，并短暂忽略旧进度回读（600ms 防抖窗口）。
- 封面加载占位闪烁与色调不固定：改为固定色调流光占位 + 淡入。
- 图标风格不统一（播放三角与其它线性图标粗细不一）。
- 按压缩放只作用在内容上、卡片背景与边框不跟随：调整 `pressClickable` 修饰符顺序，让缩放覆盖整张卡片。
- 排序弹层点选后列表在弹层背后突兀刷新：改为先收起弹层再应用排序，弹层内升降序仍即时预览。
- 键盘弹出时搜索结果与「没有找到匹配的音乐」提示被输入法遮挡：曲库页接入 `imePadding()`。
- 暂停时当前曲目行的均衡器指示器仍在逐帧重绘（待机时占满渲染线程）：改为仅在播放时运行动画，暂停后回到静止姿态。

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
