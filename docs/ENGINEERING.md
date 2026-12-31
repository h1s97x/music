# 工程化基线（ZenKit Music）

更新于 2027-01-01。记录本仓 CI、测试、覆盖率与静态检查的现状。

构建环境：Gradle `9.8.2`、AGP `9.4.1`、Kotlin `2.4.21`、JVM `17`、compileSdk / targetSdk `36`、minSdk `26`。

## CI（CNB）

`.cnb.yml` 在 `main.push` 与 `main.pull_request` 下均运行构建、单测、ktlint 与覆盖率门禁；推送到 `main` 后再由 `sync-to-github` 同步到 GitHub 同名仓库（`https://github.com/h1s97x/music.git`，`sync_mode: rebase`，凭据来自密钥仓库 `secret-env` 的 `env.yml`）。

- `main.push`：`build-and-test` 运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`；全部通过后由 `sync-to-github`（`tencentcom/git-sync`）同步到 GitHub。
- `main.pull_request`：PR 创建、重新打开或源分支推送时触发 `pull-request-check`，运行同样的单测、构建、ktlint 与覆盖率检查；不引用密钥仓库、不同步 GitHub。
- 构建环境：`ci/android.Dockerfile`（`eclipse-temurin:17-jdk-jammy` + Android cmdline-tools + `platforms;android-36`、`build-tools;36.0.0`、`platform-tools`），由 CNB 的 `docker.build` 构建并缓存。
- 公共库：通过 JitPack 坐标 `com.github.h1s97x:common:v0.1.0` 解析（首次需要联网），`settings.gradle.kts` 将 JitPack 仓库放在首位，避免其他镜像源抢先解析 `com.github.h1s97x` 坐标；本地如需源码联调，仍可通过 `-PzenkitCommonPath=<zenkit-common 目录>` 走 composite build。
- 命令：

  ```bash
  chmod +x ./gradlew
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck \
    :app:koverXmlReportDebug :app:koverVerifyDebug \
    --no-daemon --console=plain
  ```

- Gradle 缓存：声明 `gradle:/root/.gradle:copy-on-write` 数据卷。

## 本地基线（2027-01-01）

- `:app:testDebugUnitTest`：29 个测试类、300 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）。
- `:app:assembleDebug`：构建成功，产物 `app/build/outputs/apk/debug/app-debug.apk`（15,047,914 字节）。
- `:app:ktlintCheck`：主源码、单测源码与 Kotlin 脚本均通过，0 项告警。
- `:app:koverVerifyDebug`：通过（行覆盖率 17.33% ≥ 13% 门槛）。
- 本地命令：`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck :app:koverXmlReportDebug :app:koverVerifyDebug --no-daemon --console=plain`（未运行 `gradlew --stop`，未启动模拟器）。
- 未运行：Android 仪器化测试、Robolectric、真机 / 模拟器人工验收（清单见 `docs/ACCEPTANCE.md`）。`ui`（Compose 界面）、`playback`（前台播放服务）、`widget`、`data/db`（Room 生成代码与数据库）与 `data` 中依赖 `Context` / `MediaStore` / `SharedPreferences` 的实现未做运行时测试。

## 覆盖率（Kover）

- 最低门槛：`app/build.gradle.kts` 中为 `debug` 变体配置 Kover `verify` 规则 `minBound(13)`（默认 `CoverageUnit.LINE`、`AggregationType.COVERED_PERCENTAGE`），即 `:app` debug 变体行覆盖率不得低于 13%；低于门槛时 `:app:koverVerifyDebug` 失败。该任务已纳入 CNB 的 `main.push` 与 `main.pull_request` 流水线。
- 已接入 Kover Gradle 插件 `0.9.11`（`org.jetbrains.kotlinx.kover`，Apache-2.0）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未新增运行时依赖；已验证与当前 Gradle `9.8.2` / Kotlin `2.4.21` / AGP `9.4.1` 兼容。
- 生成报告：

  ```bash
  ./gradlew :app:koverXmlReportDebug --no-daemon --console=plain
  ```

  报告位置：`app/build/reports/kover/reportDebug.xml`（HTML 报告对应 `:app:koverHtmlReportDebug`，输出到 `app/build/reports/kover/htmlDebug/index.html`）。报告任务会自动触发该构建变体的单元测试。
- 基线（2027-01-01，`:app` debug 变体，300 项 JVM 单元测试）：

  | 指标 | 已覆盖 / 总数 | 覆盖率 |
  | --- | --- | --- |
| 行（LINE） | 1122 / 6474 | 17.33% |
| 指令（INSTRUCTION） | 9160 / 64221 | 14.26% |
| 分支（BRANCH） | 859 / 3505 | 24.51% |
| 方法（METHOD） | 231 / 907 | 25.47% |
| 类（CLASS） | 70 / 229 | 30.57% |

- 分包（行覆盖）：`domain` 合计 1042/1056（98.67%，其中 `model` / `library` / `format` 100%，`playback` 98.35%，`lyrics` 98.29%，`playlist` 96.64%）；`data` 含 `data/db` 72/706（10.20%，纯 JVM 的偏好与编解码逻辑已覆盖，`Context` / `MediaStore` / Room 生成代码未覆盖）；`playback` 8/480（1.67%）；`ui`（含 `components` / `theme`）0/4084；`widget` 0/106；根包（`Application` / `MainActivity` 等）0/42。
- 说明：只统计本地 JVM 单元测试（不含 `androidTest` / 真机插桩测试），范围包含 Compose UI、Room/KSP 生成代码与 `BuildConfig` 等；核心可测层 `domain` 行覆盖超过 98%，Android 依赖层待后续补测。行覆盖率门槛 13% 按当前 17.33% 基线设置，留出约 4.3 个百分点波动余量，用于防止覆盖率回退；如需继续提升需引入 Robolectric 或仪器化测试。

## 静态检查（ktlint）

- 已接入 ktlint Gradle 插件 `15.0.1`（`org.jlleitschuh.gradle.ktlint`，使用插件默认 ktlint `1.5.0`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未额外接入 detekt。
- 配置（根 `.editorconfig`）：采用 `ktlint_code_style = intellij_idea` 对齐现有写法；`ktlint_function_naming_ignore_when_annotated_with = Composable` 允许 Compose 组件首字母大写；关闭当前代码未遵循的规则：`argument-list-wrapping`、`class-signature`、`comment-wrapping`、`condition-wrapping`、`function-signature`、`multiline-if-else`、`statement-wrapping`、`trailing-comma-on-declaration-site`。其余规则全部启用。
- 为通过检查只做了不改变语义的格式化修正：主源码：`Formatters.kt` 去除字符串模板冗余花括号，`Equalizer.kt`、`LibraryScreens.kt` 拆分局部变量以符合换行规则，`MusicIcons.kt` 枚举项改为逐行，`MusicPlaybackService.kt`、`LibraryScreens.kt` 调整 import 排序，移除 1 个未使用 import；单测：`TrackTest.kt` 多行调用换行调整。
- 当前基线：`./gradlew :app:ktlintCheck` **0 项告警**；已纳入 CNB 的 `build-and-test` 与 `pull-request-check` 流水线。
- 后续可逐步开启上述关闭的规则并在 CI 中收紧，不建议使用 `ignoreFailures` 掩盖新告警。
