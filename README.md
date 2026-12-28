# ZenKit 音乐（ZenKit Music）

面向国内使用习惯的 Android 原生本地音乐播放器，全简体中文界面，纯本地离线播放，是 ZenKit 中文化工具套件的一员。

> 当前状态：**MVP 0.1.0**（debug APK 可产出，JVM 单元测试 96 个全部通过；已在 Android 16 / API 36 模拟器上对扫描、列表、正在播放、通知栏与队列做了冒烟核验）。**没有申请 `INTERNET` 权限**，不做在线音乐、账号、云同步或 AI。

## 功能（MVP，对标 OPPO ColorOS 17 系统音乐本地播放）

界面为 OPPO 风格的浅色卡片式：浅灰底、白色大圆角卡片、绿色主色（与图标一致），深色模式跟随系统。

- **本地曲库**：通过 MediaStore 扫描设备上的本地音频，四个页签：**歌曲 / 专辑 / 歌手 / 文件夹**。
  - 歌曲：按标题 / 歌手 / 专辑 / 时长 / 添加日期 / 文件夹排序，支持升序 / 降序（中文按拼音排序）；点击即从该曲开始播放当前列表。
  - 专辑：两列封面网格（封面缺失时显示渐变占位 + 音符图标），进入专辑详情可查看曲目并「播放全部」。
  - 歌手：圆形头像列表（首字），进入歌手详情可查看专辑、曲目并「播放全部」。
  - 文件夹：按目录分组，进入文件夹详情可查看曲目并「播放全部」。
  - 搜索：顶部搜索框，按歌名 / 歌手 / 专辑 / 文件名 / 文件夹多关键词（空格分隔，全部命中）过滤当前页签内容。
  - 列表排序、空状态（未授权引导 / 曲库为空 / 未找到结果 / 扫描中）。
- **播放控制**：播放 / 暂停、上一首 / 下一首、进度拖动（正在播放页大进度条 + 当前时间 / 总时长）、随机播放、循环模式（**列表循环 → 单曲循环 → 不循环** 三态切换）、播放队列（当前曲目 + 接下来播放列表，点击跳转）。
- **正在播放页**：全屏沉浸页，展示封面（读取 MediaStore 专辑封面并缓存）、标题、歌手 · 专辑、进度条与全部控制按钮；底部迷你播放条常驻，点击展开、封面进度条实时同步。
- **后台播放与通知栏**：基于 Media3 `MediaSessionService` 的前台服务，锁屏 / 通知栏 / 耳机按键可控制上一首、播放暂停、下一首；音频焦点与耳机拔出自动暂停由 ExoPlayer 接管。
- **状态持久化**：播放队列（曲目、顺序、随机状态、循环模式）、当前曲目与进度写入 `SharedPreferences`（带版本号的文本快照 `music-playback-v1`，播放中每 5 秒及切歌 / 暂停 / 退出时保存），重新打开应用自动恢复队列与进度（暂停状态，不自动出声）。
- **权限**：Android 13+（API 33+）申请 `READ_MEDIA_AUDIO`，旧版申请 `READ_EXTERNAL_STORAGE`；同时申请 `POST_NOTIFICATIONS` 用于通知栏控制。未授权时展示中文引导卡片，可一键授权或跳转系统设置；回到前台自动重新检查授权状态。
- **不联网**：无 `INTERNET` 权限，无在线源、无广告、无统计、无账号。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，JVM 17
- minSdk 26 / targetSdk 36 / compileSdk 36
- 播放内核：**Media3 1.11.2**（`media3-exoplayer` + `media3-session`，`MediaSessionService` + `MediaController`）
- 共享设计系统：`com.zenkit:common`（本仓库不修改，通过 `-PzenkitCommonPath` 引用本地源码）
- 持久化：`SharedPreferences` + 纯 Kotlin 文本快照编解码（`PlaybackStateCodec`）
- 依赖原则：除 Compose / AndroidX / Media3 / `zenkit-common` 外不引入额外三方库；未使用 GMS、Firebase、广告或统计 SDK

> 说明：APK 合并清单里会带入 Media3 自带的 `ACCESS_NETWORK_STATE`（普通权限，仅用于读取网络状态，Media3 内部初始化需要），应用**没有** `INTERNET` 权限，无法发起任何网络请求。

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/music/
  MainActivity.kt / MusicApplication.kt  单 Activity 入口、AppContainer（SharedPreferences / 仓库 / 播放桥 / 控制器连接）
  domain/
    model/Track.kt                        Track 模型、路径工具、TrackFactory（空值与 MediaStore "<unknown>" 归一为中文占位）
    library/LibraryModels.kt              Album / Artist / Folder / LibrarySnapshot
    library/LibraryOrganizer.kt           从平铺曲目构建专辑 / 歌手 / 文件夹（拼音排序、曲目号排序、主歌手统计）
    library/LibrarySearch.kt              多关键词 AND 搜索（歌曲 / 专辑 / 歌手 / 文件夹）
    library/TrackSorter.kt                6 种排序键 + 升降序，中文 Collator
    playback/PlaybackQueue.kt             纯 Kotlin 播放队列引擎：顺序 / 随机排列、循环三态、上一首 / 下一首 / 跳转
    playback/PlaybackStateCodec.kt        带版本号的文本快照编解码（转义、校验、损坏修复）
    playback/PlaybackUiState.kt           播放界面状态模型与派生列表（循环顺序、接下来播放）
    format/Formatters.kt                  时长 / 进度格式化、文案摘要、权限规则
  data/
    KeyValueStore.kt                      KeyValueStore 接口 + SharedPreferencesStore
    MediaStoreAudioSource.kt              MediaStore 查询（API 29+ 读取相对路径，8–10 兼容）
    MusicRepository.kt                    曲库 StateFlow 仓库 + PlaybackPreferences
  playback/
    MusicPlaybackService.kt               MediaSessionService：ExoPlayer、通知栏、队列引擎驱动、快照恢复与定时保存
    PlaybackConnection.kt                 MediaController 连接、MediaItem 映射、进程内 PlaybackHub（StateFlow）
  ui/
    MusicApp.kt                           根组合：页面切换、返回键层级、权限请求、迷你播放条 / 正在播放 / 队列弹层
    MusicViewModel.kt                     曲库 / 播放 / 进度状态与全部动作（StateFlow）
    LibraryScreens.kt                     首页四页签、搜索、排序弹窗、专辑 / 歌手 / 文件夹详情、歌曲行
    NowPlayingScreen.kt                   正在播放页、播放队列底部弹层、迷你播放条
    components/MusicIcons.kt              自绘 Canvas 图标（不依赖 material-icons-extended）
    components/AlbumArt.kt                专辑封面加载与 LruCache
    theme/MusicTheme.kt                   配色、圆角、深浅色主题（基于 zenkit-common 形状）
app/src/main/res/
  mipmap-*/                              应用图标（ZenKit v1：自适应图标前景 / 背景层 + 旧版回退 PNG）
  drawable/ic_notification.xml           通知栏小图标
  values/strings.xml / themes.xml        全部中文文案与主题
app/src/test/java/com/zenkit/music/domain/
  model/ library/ playback/ format/      纯 Kotlin 单元测试（96 个）
```

## 构建与测试

```bash
# 依赖缓存放在 F 盘，避免占满 C 盘
export GRADLE_USER_HOME=F:/gradle

# 单元测试 + 调试包
./gradlew :app:testDebugUnitTest :app:assembleDebug \
  -PzenkitCommonPath=F:/code/h1s97x/zenkit-common
```

- 调试 APK：`app/build/outputs/apk/debug/app-debug.apk`
- 测试报告：`app/build/reports/tests/testDebugUnitTest/index.html`
- 依赖仓库走腾讯云镜像（见 `settings.gradle.kts`），mavenCentral 不可达时也能构建。

## 权限说明

| 权限 | 用途 | 申请时机 |
| --- | --- | --- |
| `READ_MEDIA_AUDIO`（API 33+） | 读取本地音频与专辑封面 | 首次进入首页点击「授权访问」 |
| `READ_EXTERNAL_STORAGE`（API ≤ 32，`maxSdkVersion=32`） | 旧系统读取本地音频 | 同上 |
| `POST_NOTIFICATIONS`（API 33+） | 显示媒体播放通知 | 同上 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | 后台播放前台服务 | 普通权限 |
| `WAKE_LOCK` | 播放期间保持 CPU 唤醒 | 普通权限 |
| `ACCESS_NETWORK_STATE` | Media3 库合并带入（仅检查网络状态） | 普通权限；**无 `INTERNET`** |

## 图标

应用图标来自 ZenKit v1 统一图标（key = `music`）：`mipmap-xxxhdpi/ic_launcher_foreground.png` 与 `ic_launcher_background.png` 作为自适应图标前景 / 背景层（`mipmap-anydpi-v26/ic_launcher.xml`、`ic_launcher_round.xml`），`mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher.png` 与 `ic_launcher_round.png` 作为旧系统回退。

## 隐私

应用不申请网络权限，曲库、播放记录、队列与进度只保存在本机（MediaStore 与应用私有 `SharedPreferences`），不会上传任何数据。

## 已知限制与未做项

- 仅支持本地音频；不含在线音乐、歌词、均衡器、睡眠定时、音效、歌单管理、桌面小部件、音视频同步 MV。
- 封面只读取系统媒体库已缓存的专辑封面（`content://media/external/audio/albumart/<id>` / `loadThumbnail`），不内置封面抓取或手动选图。
- 播放进度恢复为暂停态，不会在打开应用时自动出声。
- 仅提供简体中文，无多语言。
- 未做真机长时间播放稳定性 / 锁屏交互 / 多机型兼容性验证（仅在 API 36 模拟器上做了冒烟核验）。
