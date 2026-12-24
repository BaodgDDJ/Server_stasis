# Server Stasis 1.2.0

> 无人在线时让世界“冬眠”，玩家回来时立刻恢复运转。
>
> 一个面向 Minecraft 1.21.1 / NeoForge 的轻量服务端模组。

Server Stasis 基于 Hrodebert81 的 Server Stasis 1.0.0（MIT License）。1.2.0 在本地 1.1.0「Stability Edition」六轮稳定性修订的基础上，补齐完整资源与构建工程，并把状态机变成可自动测试、可重复构建、可校验产物的发布版本。

## 🌐 多语言项目主页

[**打开 Server Stasis 项目主页 →**](https://baodgddj.github.io/Server_stasis/)

**简体中文 · English · 繁體中文 · 日本語 · 한국어 · Español** —— 支持自动语言识别与手动切换。主页包含产品特性、可交互的状态机游乐场、两条版本线下载、质量验证证据与参与共建入口。页面完全静态、零第三方请求，源码与翻译维护说明在 [`site/`](site/README.md)。

[![Server Stasis 多语言项目主页预览](site/assets/preview-desktop.webp)](https://baodgddj.github.io/Server_stasis/)

## 📦 版本与下载

项目同时维护两条清晰的版本线，两个版本都有独立标签、GitHub Release、主 Jar、源码 Jar 与 SHA-256 校验文件：

| 版本 | 定位 | 运行 / 构建基线 | 维护位置与下载 |
|---|---|---|---|
| **V1.2.0**（Latest，推荐新部署） | 最新正式版，包含最新功能与构建基线 | 构建基线 NeoForge `21.1.268`；Minecraft `[1.21.1,1.22)`；NeoForge `[21.1.0,)`；JDK 21 | [`main`](https://github.com/BaodgDDJ/Server_stasis/tree/main) · [Release v1.2.0](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.0) |
| **V1.1.0 — Stability Edition**（维护线） | 为希望保持在 V1.1.0 保守基线、同时获得稳定性修订与质量门禁的服主维护 | 构建基线 NeoForge `21.1.194`；Minecraft `[1.21.1]`；NeoForge `[21.1.0,)`；JDK 21 | [`release/1.1.0`](https://github.com/BaodgDDJ/Server_stasis/tree/release/1.1.0) · [Release v1.1.0](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.1.0) |

维护策略：

- **V1.2.x** 是默认开发主线，承载新功能、新依赖基线与持续质量改进。
- **`release/1.1.0`** 保留六轮 Stability Edition 修订与 V1.1.0 的 NeoForge `21.1.194` / Minecraft `1.21.1` 基线，只回移稳定性、兼容性、安全性、测试和构建修复。V1.1.0 的 GitHub Release 明确标记为**非 Latest**，不会取代 V1.2.0。
- 每个 Release 均附 `serverstasis-<version>.jar`、`serverstasis-<version>-sources.jar`、`serverstasis-<version>.jar.sha256`；运行只安装主 Jar。下载后请用校验文件验证完整性，并为所选基线备份世界与模组列表。

## v1.2.0 做了什么

- **恢复完整工程**：将上游仓库的 logo、语言文件、许可证、`.gitignore`、Gradle Wrapper 和 GitHub Actions 工作流与本地稳定性源码合并，版本统一为 `1.2.0`。
- **升级构建基线**：Gradle Wrapper 固定为 `8.14.3`（带官方 SHA-256 校验），以 JDK 21 构建，针对 NeoForge `21.1.268`，声明兼容 Minecraft `[1.21.1,1.22)`、NeoForge `[21.1.0,)`。
- **修复一个生命周期缺陷**：旧代码在 `StasisController.stop()` 里注销的是控制器对象，而真正注册到事件总线的是 `ServerStasis` 模组实例。1.2.0 在 `onServerStopped` 中注销正确的实例，再清理控制器。
- **让状态机可测试**：抽出 `StasisHost`、`StasisSettings` 两个小接口/值对象，并注入时钟与配置源；生产环境仍直接适配 `MinecraftServer`，单元测试无需启动游戏。
- **自动化质量门禁**：新增 23 个确定性单元测试；`verifyJar` 校验产物文件名、大小、必需条目、展开后的模组元数据，并生成 SHA-256。
- **可重复产物与持续交付**：归档采用稳定顺序与固定时间戳，同时产出主 Jar 与源码 Jar；GitHub Actions 在 Ubuntu、Windows 上执行清洁构建，带 `v*` 标签推送时校验版本并创建 Release、附加 Jar 与校验和。

## 环境要求

| 用途 | 要求 |
|---|---|
| 运行模组 | Minecraft `1.21.1`，NeoForge `21.1.0+`（构建基线 `21.1.268`），Java 21 |
| 本地构建 | JDK 21；无需全局安装 Gradle（使用项目 Wrapper 8.14.3） |
| 安装位置 | 仅服务端。客户端不需要安装，也不能替代服务端模组 |

## 安装

1. 从 GitHub Actions 构建产物或 Release 下载 `serverstasis-1.2.0.jar`。
2. 将 Jar 放入服务端 `mods/` 目录。
3. 确认服务端使用 Java 21 与兼容的 NeoForge 21.1.x，然后正常启动。
4. 首次启动会生成 `config/serverstasis-common.toml`。

> 只把主 Jar（`serverstasis-1.2.0.jar`）放进 `mods/`；`-sources.jar` 是源码压缩包，不用于运行，`.sha256` 用于校验下载完整性。

## 工作原理

- 服务器启动后先进入**启动保护期**（`startupGraceSeconds`），保护期内不发起新的自动冻结。
- 保护期结束且连续无人在线达到 `emptyDelaySeconds` 后，可选保存世界，再通过原版 `/tick freeze` 的底层接口冻结游戏刻。
- 最后一名玩家退出时重置倒计时；玩家登录时会立即解除**本模组自己持有**的冻结，即使此时配置已改为禁用。
- 模组只解除自己造成的冻结。管理员手动执行的 `/tick freeze` 默认被尊重，显示为 `EXTERNAL_FROZEN`，且不计入模组冻结统计。
- 将 `respectManualFreeze` 设为 `false` 时，模组会接管并解除外部冻结（无论是否有人在线），随后从零点重新开始空服倒计时。
- 配置按完整快照读取。运行中读取失败会保留上一组有效值，并把 `configUnavailable=true`；从未成功读取过则保持安全的禁用状态。注意：该保护只覆盖控制器读取，无法拦截 NeoForge 在启动阶段解析损坏 TOML 的失败。

## 配置

文件：`config/serverstasis-common.toml`（COMMON 配置；多数项按检查周期热读取，无需重启）。

| 配置项 | 默认值 | 范围 | 说明 |
|---|---:|---:|---|
| `enabled` | `true` | 布尔 | 总开关 |
| `emptyDelaySeconds` | `60` | `0..86400` | 空服多久后冻结；`0` 表示判定通过后立即冻结并跳过倒计时日志 |
| `startupGraceSeconds` | `120` | `0..86400` | 开服保护期，期间不发起新冻结，但已有冻结的恢复/同步照常工作 |
| `retryDelaySeconds` | `30` | `1..3600` | 冻结或状态评估失败后的退避时间 |
| `saveBeforeFreeze` | `true` | 布尔 | 冻结前是否保存世界；保存返回失败或抛异常只记录警告，不阻断冻结 |
| `respectManualFreeze` | `true` | 布尔 | 是否保留管理员手动冻结；`false` 时接管解除并重新计时 |
| `stateCheckIntervalSeconds` | `10` | `5..3600` | 状态评估周期 |
| `debug` | `false` | 布尔 | 每次评估输出一行状态调试日志 |

## 命令

需要权限等级 3（OP）。命令均以 `/stasis` 开头：

| 命令 | 作用 |
|---|---|
| `/stasis status` | 查看状态、冻结所有权、冻结次数、失败次数与冻结时长 |
| `/stasis disable` | 运行时禁用逻辑；解除本模组的冻结，不动外部冻结 |
| `/stasis enable` | 重新启用；禁用期间重置倒计时，确认原因会随返回值/聊天栏给出 |
| `/stasis resume` | 手动解除本模组持有的冻结；外部冻结会返回 `Nothing to resume.` |

`/stasis status` 的主要字段：`state`、`configUnavailable`、`enabled`、`frozen`、`ownsFreeze`、`players`、`freezes`、`failures`、`currentFrozenSeconds`、`totalFrozenSeconds`、`frozenSeconds`（为兼容保留，等于累计值）。状态枚举：`STOPPED`、`DISABLED`、`ACTIVE`、`COUNTDOWN`、`AUTO_FROZEN`、`EXTERNAL_FROZEN`、`RETRY_WAIT`。

## 从源码构建与测试

需要 JDK 21，建议直接设置 `JAVA_HOME`。Windows PowerShell：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-21.0.13.103-hotspot'  # 换成你的 JDK 21
.\gradlew.bat clean build --console=plain
```

Linux / macOS / Git Bash：

```bash
export JAVA_HOME=/path/to/jdk-21
./gradlew clean build --console=plain
```

常用任务：

| 命令 | 说明 |
|---|---|
| `./gradlew test` | 只跑 23 个控制器单元测试（JUnit 5） |
| `./gradlew verifyJar` | 构建并校验主 Jar、生成 `.sha256` |
| `./gradlew clean build` | 清洁构建；`build → check → verifyJar`，测试或产物校验不通过即失败 |

Linux/macOS 使用 `./gradlew`，Windows 使用 `.\gradlew.bat`。构建产物位于 `build/libs/`：

- `serverstasis-1.2.0.jar` — 可安装的模组主 Jar
- `serverstasis-1.2.0-sources.jar` — 源码 Jar
- `serverstasis-1.2.0.jar.sha256` — 主 Jar 的 SHA-256，格式与 `sha256sum -c` 兼容

在 Linux 上可这样验签：

```bash
(cd build/libs && sha256sum -c serverstasis-1.2.0.jar.sha256)
```

`verifyJar` 会检查且仅接受完整产物：文件名必须为 `serverstasis-1.2.0.jar`、大小不低于 1 MB、包含清单与展开后的 `META-INF/neoforge.mods.toml`、`modId="serverstasis"`、`version="1.2.0"`、`environment="SERVER"`、三个模组类、logo 与语言资源；元数据不能残留未展开的 `${...}`。归档关闭时间戳并以可重现顺序写入。

### 本机网络提示（不写入仓库）

若当地网络无法直连 `maven.neoforged.net` / Maven Central，Gradle 可能停在依赖下载。这是网络问题，不是源码错误。请让 Gradle 使用可用代理，或通过本机 Gradle init 脚本把 NeoForged 仓库指向官方 CDN 镜像；不要把本机代理端口或绝对 JDK 路径提交到仓库。IDE 中可把 `java.import.gradle.java.home` 指向 JDK 21，而 Java 语言服务器本身可以继续使用新版 JDK。

## 持续集成与发布

[`.github/workflows/build.yml`](.github/workflows/build.yml)：

- `push`、`pull_request`、手动 `workflow_dispatch` 触发。
- `build` 矩阵：`ubuntu-latest`、`windows-latest`，使用 Temurin JDK 21 与 `gradle/actions/setup-gradle`，执行 `clean build`（包含单元测试与 Jar 校验）。
- 成功时上传 Jar、源码 Jar 与校验和，保留 30 天；失败时额外上传测试与构建报告，保留 7 天。
- 推送 `v*` 标签且两个平台都成功后，`release` 任务校验 `v${GITHUB_REF_NAME}` 等于 `gradle.properties` 的 `mod_version`，用内置 `GITHUB_TOKEN` 创建 GitHub Release 并附加 Linux 产物。

## 多 Agent 协作与风险控制

项目内置 [ServerStasis 构建验证 Skill](.github/skills/serverstasis-build-verification/SKILL.md)，用于构建、CI、发布和多 Agent 交接时统一证据口径。

提交拉取请求前请使用 [PR 模板](.github/PULL_REQUEST_TEMPLATE.md)，并按 [风险与交接管理](RISK_MANAGEMENT.md) 记录责任人、证据、剩余风险、阻断项和回滚点。不得把“未尝试”“权限拒绝”“本地通过”“CI通过”“专用服务端通过”和“生产客户端验证通过”混为一谈。

发布新版本时：更新 `gradle.properties` 的 `mod_version`（以及 `ServerStasis` 初始化日志/源码 Jar 名称对应的版本）、更新文档、运行 `clean build`、提交、打签名标签并推送：

```bash
git tag -a v1.2.0 -m "Server Stasis 1.2.0"
git push origin main --follow-tags   # 或推送修复分支并合并后打标签
```

标签名必须为 `v<mod_version>`，例如 `v1.2.0`。

## 测试范围与已知边界

- **已由单元测试覆盖**：零延迟/零保护期、启动保护期、检查周期、空服倒计时、玩家登录解除自有冻结、冻结时长累计、外部冻结（`respectManualFreeze` 开/关、空服/有人）、禁用与重新启用、重复启用、配置首次失败/旧快照/恢复、保存失败或异常、冻结失败退避重试、快速进出的活动宽限、外部解冻清理所有权、冻结中增大保护期、命令边界、停止异常清理等 23 个场景。
- **已在真实专用服务端冒烟（无客户端）**：以 JDK 21 实际启动 NeoForge `21.1.268` Dedicated Server，模组加载并初始化 1.2.0；空服经过启动保护期与倒计时后自动冻结；**冻结后仍持续收到 `ServerTickEvent.Post` 并每 5 秒评估状态（T1 通过）**；`/stasis status` 的当前/累计冻结秒数正确递增，`/stasis resume`、`disable`、`enable` 生效且重新计时、累计不重复；管理员 `/tick freeze` 显示 `EXTERNAL_FROZEN` 且不计时；管理员 `/tick unfreeze` 清理自有冻结所有权并保留累计；热重载 `respectManualFreeze=false` 后自动接管解除外部冻结并重新倒计时；RCON `stop` 优雅停服、无 tick 异常。详细数据与原始日志位置记录在 [CHANGELOG.md](CHANGELOG.md) 与 [TEST_PLAN.md](TEST_PLAN.md)。
- **仍需实机回归**：真实客户端登录后的自动恢复（T2/T4c）、真实存档故障/磁盘只读（T9）、真实玩家快速进出事件（T10）、完整冻结行为矩阵的客户端侧（T14）、损坏 TOML 启动（T6b 后半）、与 200+ 模组共存（T13）。单元测试通过伪主机与伪时钟驱动同一状态机；无玩家专用服务端冒烟也不等同于客户端/生产服全量验证。
- 1.1.0 CHANGELOG 中列出的行为约定继续保留；本轮只做了必要的可测试性重构、版本/文档/CI 补齐与上述事件总线修复。

## 项目结构

```text
.github/workflows/build.yml   # 双平台 CI + 标签发布
.github/workflows/pages.yml   # 多语言站点校验与 GitHub Pages 部署
site/                         # 六语言静态主页、字典、生成器与站点说明
gradle/wrapper/               # 固定版本且带校验的 Wrapper
src/main/java/...             # 模组入口、配置、控制器、主机端口/设置快照
src/main/resources/           # logo 与语言资源
src/main/templates/           # 展开版本属性的 mod 元数据模板
src/test/java/...             # JUnit 5 控制器测试
build.gradle                  # 构建、测试、可重现归档、verifyJar
gradle.properties             # 版本与 NeoForge/Minecraft 基线
TEST_PLAN.md / CHANGELOG.md   # 测试计划与版本记录
```

## 许可与致谢

- 原作者：**Hrodebert81**；本项目为其 Server Stasis 的衍生修订版。
- 许可证：[MIT](LICENSE.txt)。
- 仓库：<https://github.com/BaodgDDJ/Server_stasis>。
