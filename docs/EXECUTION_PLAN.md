# ZenKit Music 执行计划

## P0 — Repository scaffold

- [x] 明确 Android 原生技术路线（Kotlin + Jetpack Compose + Material 3，纯本地、无 `INTERNET`）
- [x] 建立单模块 Android app 骨架（`app/` + 纯 Kotlin `domain/`），对齐 weather / calendar / clock / calculator / notes 工程结构
- [x] 接入 `zenkit-common`（`-PzenkitCommonPath` 本地组合构建，不修改共享库）
- [x] 配置 `origin` 为 `https://cnb.cool/h1s97x/apps/music.git`，分支 `main`
- [x] 中文文档：`README.md`、`docs/EXECUTION_PLAN.md`、`CHANGELOG.md`

## P1 — Domain 层（纯 Kotlin）

- [x] `domain/model`：Track 模型、路径工具（文件夹分组）、TrackFactory 归一化（含 `<unknown>` 占位）
- [x] `domain/library`：专辑 / 歌手 / 文件夹归组、中文拼音排序、多关键词搜索、6 种排序键
- [x] `domain/playback`：队列引擎（顺序 / 随机排列、循环三态 OFF→ALL→ONE、自动与手动切歌区分、即将播放列表）
- [x] `domain/playback`：播放快照编解码（版本号、转义、校验、损坏修复）
- [x] `domain/format`：时长 / 进度格式化、文案摘要、权限规则
- [x] 纯 Kotlin 单元测试（JVM，96 个）

## P2 — 数据与媒体扫描

- [x] `MediaStoreAudioSource`：查询本地音频（`IS_MUSIC != 0 AND DURATION >= 1000`），API 29+ 读取 `RELATIVE_PATH`，Android 8–10 兼容
- [x] `MusicRepository`：扫描结果 `StateFlow`，未授权 / 无结果降级为空
- [x] `PlaybackPreferences`：队列与进度持久化

## P3 — 播放内核与后台

- [x] Media3 1.11.2 `ExoPlayer` + `MediaSessionService` 前台服务
- [x] 以 `PlaybackQueue` 为唯一顺序来源：禁用 ExoPlayer 自动切歌，通过 `ForwardingPlayer` 接管上一首 / 下一首 / 循环 / 随机
- [x] 通知栏媒体控制（上一首 / 播放暂停 / 下一首）、音频焦点、耳机拔出自动暂停
- [x] 播放状态与进度持久化（暂停 / 切歌 / 退出保存，播放中每 5 秒保存；启动时恢复为暂停态）
- [x] 进程内 `PlaybackHub`（StateFlow）桥接服务与 UI，`MediaController` 下发控制命令

## P4 — Compose 界面

- [x] 主题：ColorOS 风格浅色卡片 + 深色模式（绿色主色与图标一致，大圆角卡片）
- [x] 首页：标题与曲目数、搜索框、四页签（歌曲 / 专辑 / 歌手 / 文件夹）、排序弹窗
- [x] 歌曲列表、专辑两列网格、歌手列表、文件夹列表、对应详情页与「播放全部」
- [x] 迷你播放条、全屏正在播放页（封面 / 标题 / 歌手 / 进度拖动 / 随机 / 循环 / 队列）
- [x] 播放队列底部弹层（当前曲目 + 接下来播放，点击跳转）
- [x] 权限引导卡片、空曲库、无搜索结果、扫描中状态；返回键层级
- [x] 自绘 Canvas 图标，避免引入 material-icons-extended

## P5 — 图标与发布准备

- [x] 接入 ZenKit v1 统一图标（key = `music`）：自适应图标前景 / 背景层 + 旧版回退 PNG，`AndroidManifest` 指向 `@mipmap/ic_launcher`
- [x] `assembleDebug` 构建通过并记录 APK 路径 / 大小
- [x] 模拟器冒烟核验（Android 16 / API 36）：扫描、列表、播放、通知栏、队列、持久化
- [ ] 真机长时间播放、锁屏 / 耳机按键、多机型兼容性验收
- [ ] 歌词、均衡器、睡眠定时、歌单、桌面小部件等增强功能（不在 MVP 范围）

## MVP — 0.1.0（对标 ColorOS 17 本地播放）

- [x] MediaStore 扫描与四入口曲库（歌曲 / 专辑 / 歌手 / 文件夹）
- [x] 搜索、6 种排序、升降序
- [x] 播放 / 暂停 / 上一首 / 下一首 / 进度拖动 / 随机 / 循环（列表 → 单曲 → 不循环）/ 队列
- [x] 正在播放页、迷你播放条、播放队列弹层
- [x] 后台播放与通知栏控制、状态与进度持久化
- [x] Android 13+ / 旧版媒体权限与空状态引导
- [x] 纯本地无 `INTERNET` 权限
- [x] 100 个 JVM 单元测试全部通过（0.1.0 为 96 个，0.2.0 新增封面占位色调 4 个）

## P6 — 0.2.0 视觉与动效升级（功能范围不变）

- [x] 主题令牌：完整色板、圆角体系、发丝 / 选中描边、页签轨道、顶部渐隐、字体层级、等宽数字
- [x] 动效基础组件：`Motion.kt`（按压反馈 + 触感、错峰入场、流光、均衡器柱、播放暂停动效图标、骨架块）
- [x] 自绘图标描边统一，播放三角改为填充 + 描边
- [x] 封面加载：占位色调规则（带单测）、流光占位 → 淡入、模糊封面背景
- [x] 曲库页：页签指示器、列表入场 / 位移、骨架屏、空状态重绘、排序底部弹层
- [x] 播放相关：正在播放页封面背景与切歌交叉淡入、大播放键、随机 / 循环颜色动画、队列底部弹层进出手势、迷你播放条进度与按压反馈
- [x] 页面转场：详情页推进 / 退回、迷你播放条滑入滑出、播放页自底部滑入
- [x] 修复：进度条拖动回弹（乐观更新）、封面加载闪烁、图标粗细不统一、按压缩放不覆盖卡片背景、排序弹层选中后先收起再应用、键盘遮挡搜索结果与无结果提示、暂停时均衡器指示器逐帧重绘
- [x] 模拟器逐屏自检（浅色 + 深色，两轮）：浅色覆盖首页四页签 / 排序弹层 / 搜索（输入、清空、无结果 + 键盘）/ 专辑・歌手・文件夹详情 / 迷你播放条 / 正在播放页 / 队列 / 随机・循环 / 进度拖动 / 通知栏控制；深色覆盖首页歌曲・专辑 / 排序弹层 / 正在播放页 / 队列 / 歌手・文件夹列表与详情 / 专辑详情 / 扫描中骨架屏。未复测项（空曲库完成态、未授权卡片、深色搜索无结果 + 键盘、深色通知栏、动效逐帧、触感）见 README「已知限制与未做项」
- [x] `:app:testDebugUnitTest` 与 `:app:assembleDebug` 复核（9 个测试类 100 个测试全部通过；APK 14,526,089 字节）
