# 音乐

## 应用简介

本地音乐播放器，默认简体中文界面（另提供英语、繁体中文、日语、韩语翻译），通过系统媒体库读取本机音频并离线播放。不申请网络权限，无在线音乐、账号、云同步、广告或统计。

当前版本：0.0.4。

## 主要功能

- **本地曲库**：歌曲 / 专辑 / 歌手 / 文件夹四个页签；歌曲可按标题、歌手、专辑、时长、添加日期、文件夹排序并支持升序 / 降序（中文按拼音排序），排序方式在重启后保持。
- **专辑、歌手与文件夹**：专辑两列封面网格（封面缺失时显示渐变占位），歌手与文件夹按目录分组，均可进入详情查看曲目并「播放全部」。
- **搜索**：按歌名、歌手、专辑、文件名、文件夹多关键词（空格分隔，需全部命中）过滤当前页签。
- **播放控制**：播放 / 暂停、上一首 / 下一首、进度拖动（拖动只预览时间，松手后才跳转）、随机播放、循环模式（列表循环 / 单曲循环 / 不循环）。
- **无缝播放**：曲目之间由播放器原生衔接，切歌无停顿；随机 + 列表循环播完一轮后自动重排后续曲目；「播完当前曲目」睡眠定时仍会在曲末暂停，与无缝衔接不冲突。
- **播放队列**：在队列弹层查看当前全部曲目顺序，点击任意曲目跳播，支持上移 / 下移调整顺序与移除单项；移除正在播放的曲目后自动切到下一首；在正在播放页上滑即可拉出队列。可把当前队列保存为命名队列（最多 10 条），随时切换或恢复，切换后保持当前播放 / 暂停状态。
- **正在播放页**：封面、标题、歌手与专辑、进度条和全部控制按钮；背景由封面取色生成渐变（Android 12 及以上且内存充足时叠加轻模糊，低性能设备降级为纯渐变）；点封面或歌词按钮切换歌词；底部迷你播放条常驻，可展开正在播放页。
- **后台播放**：基于 Media3 的前台播放服务，锁屏、通知栏与耳机按键可控制播放；音频焦点变化与耳机拔出自动暂停。
- **状态恢复**：重新打开应用自动恢复播放队列、当前曲目与进度，恢复后为暂停状态，不自动出声。
- **睡眠定时**：5 / 10 / 15 / 30 / 60 分钟或「播完当前曲目」后自动暂停，最后 10 秒音量渐弱后停止。
- **均衡器**：五段增益曲线（60 Hz – 14 kHz），内置原声 / 流行 / 摇滚 / 爵士 / 古典预设与自定义调节；依赖系统均衡器，不支持时给出提示。
- **歌单、收藏与最近播放**：新建、重命名、删除歌单，从曲库挑选歌曲加入或移出并可调整顺序，歌单内支持「播放全部」；播放页一键收藏，首页新增「收藏」「最近」页签；文件失效的记录置灰保留。
- **歌词**：通过系统文件选择器导入 `.lrc`（保存在应用私有目录，自动识别 UTF-8 / GB18030 / UTF-16），自动识别同目录同名 `.lrc`，并读取内嵌歌词；正在播放页同步滚动高亮、点击歌词行跳转进度，手动滚动后暂停自动跟随 3 秒，无歌词时给出导入入口。
- **自定义封面**：从相册选择专辑封面（压缩保存到应用私有目录），可随时恢复默认封面。
- **桌面小部件**：显示当前曲目、歌手、封面、播放进度条与「已播放 / 总时长」，支持上一首、播放 / 暂停与下一首，点击小部件打开应用。
- **多语言**：内置简体中文、英语、繁体中文、日语、韩语字符串资源，界面、通知与小部件文案随系统语言切换。

## 系统要求

- Android 8.0（API 26）及以上，targetSdk 36

## 安装与构建

需要 JDK 17 与 Android SDK 36。项目依赖共享库 `zenkit-common`（JitPack 坐标 `com.github.h1s97x:common:v0.1.0`，仓库 `https://jitpack.io`，首次解析需要联网）。如果本地有 zenkit-common 源码，可加 `-PzenkitCommonPath=<zenkit-common 目录>` 以源码方式一起构建。

```bash
./gradlew :app:assembleDebug
```

调试包输出在 `app/build/outputs/apk/debug/app-debug.apk`，版本号由 `gradle.properties` 的 `VERSION_NAME` / `VERSION_CODE` 管理。

## CI 与覆盖率

- **持续集成**：CNB 通过 `.cnb.yml` 与 `ci/android.Dockerfile`（JDK 17 + Android SDK 36）运行流水线，并挂载 `gradle:/root/.gradle:copy-on-write` 缓存：
  - 推送 `main`：`build-and-test` 运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`；同一推送还会由 `sync-to-github` 同步到 GitHub 同名仓库。
  - Pull Request 到 `main`：`pull-request-check` 运行同样的测试、构建、ktlint 与覆盖率检查；不引用密钥、不同步 GitHub。
- **覆盖率**：使用 Kover Gradle 插件 `0.9.11`（Apache-2.0），仅统计 `:app` debug 变体的本地 JVM 单元测试（29 个测试类 / 300 项测试），不包含 `androidTest` / 真机插桩测试；统计范围包含 Compose UI、Room/KSP 生成代码、依赖 `Context` / `MediaStore` 的实现与 `BuildConfig` 等。
- **最低门槛**：`app/build.gradle.kts` 的 Kover 验证规则要求 debug 变体行覆盖率（LINE）不低于 **13%**（`minBound(13)`），低于门槛时 `koverVerifyDebug` 失败并阻断流水线。
- **当前基线（2027-01-01）**：行 17.33%（1122 / 6474）、指令 14.26%（9160 / 64221）、分支 24.51%（859 / 3505）、方法 25.47%（231 / 907）、类 30.57%（70 / 229）。门槛按当前行覆盖率留出约 4.3 个百分点波动余量。
- **本地执行**：

  ```bash
  # 单测、构建、ktlint 与覆盖率门槛一次跑完
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck \
    :app:koverXmlReportDebug :app:koverVerifyDebug

  # 单独生成 HTML / XML 覆盖率报告（会自动运行 debug 单测）
  ./gradlew :app:koverHtmlReportDebug :app:koverXmlReportDebug
  ```

  本地首次构建如未发布 JitPack 依赖，可在命令后追加 `-PzenkitCommonPath=<zenkit-common 源码目录>`。覆盖率报告位于 `app/build/reports/kover/htmlDebug/index.html` 与 `app/build/reports/kover/reportDebug.xml`。

## 权限与隐私

| 权限 | 用途 |
| --- | --- |
| `READ_MEDIA_AUDIO`（API 33+） | 读取本地音频与专辑封面 |
| `READ_EXTERNAL_STORAGE`（maxSdkVersion=32） | Android 12 及以下读取本地音频 |
| `POST_NOTIFICATIONS`（API 33+） | 显示媒体播放通知 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | 支持后台播放的前台服务 |
| `WAKE_LOCK` | 播放期间保持 CPU 唤醒 |
| `MODIFY_AUDIO_SETTINGS` | 系统均衡器调节音效 |
| `ACCESS_NETWORK_STATE` | Media3 库合并带入，仅用于检查网络状态 |

- 不声明 `INTERNET` 权限，应用无法发起任何网络请求。
- 曲库、播放队列与进度只保存在本机（系统媒体库与应用私有 SharedPreferences），不会上传。
- 歌单、歌词、自定义封面与均衡器设置只保存在本机应用私有存储（外部文件仅通过系统文件 / 相册选择器读取，不申请额外存储权限）。

## 已知限制

- 仅支持本地音频，不含在线音乐。
- 均衡器依赖系统内置 Equalizer，部分机型可能不支持。
- 已保存队列最多 10 条，达到上限后需先删除旧队列才能继续保存。
- 无缝衔接效果取决于音频格式与编码（带编码器延迟 / 填充信息的 MP3、FLAC 等可真正无缝），普通曲目间仍可能有极短间隔。
- 桌面小部件播放进度每秒刷新一次（仅播放时更新）；部分桌面启动器可能延迟或限制高频刷新。
- 封面默认读取系统媒体库已缓存的专辑封面，也可从相册手动更换（保存在本机应用私有目录）。
- 播放进度恢复后处于暂停状态，不会自动出声。
- 歌曲 / 歌手 / 专辑 / 文件夹缺失时的占位文案（未知歌曲、未知歌手、未知专辑、未知文件夹）仍固定为简体中文。
- 英语、繁体中文、日语、韩语翻译由开发者补充，尚未经母语者审校。

## 许可证

本项目采用 [Apache License 2.0](LICENSE)。

Copyright 2026 H1S97X
