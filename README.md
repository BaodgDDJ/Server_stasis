# Server Stasis 1.2.2

> 无人在线时让世界“冬眠”，玩家回来时立刻恢复运转。
>
> 一个面向 Minecraft 1.21.1 / NeoForge 的轻量服务端模组。

Server Stasis 基于 Hrodebert81 的 Server Stasis 1.0.0（MIT License）。1.2.2 是 1.2.1 的可靠性修复补丁：空闲备份改为以 Minecraft 命令回调确认接受才计成功，并在冻结前探测关键存档写入目标、用 `saveWarnings` 给出可观测风险提示。它保留可选空闲备份、Gradle 生成版本、完整资源、测试、CI 与多语言主页工程。

## 🌐 多语言项目主页

[**打开 Server Stasis 项目主页 →**](https://baodgddj.github.io/Server_stasis/)

**简体中文 · English · 繁體中文 · 日本語 · 한국어 · Español** —— 支持自动语言识别与手动切换。主页包含产品特性、可交互的状态机游乐场、两条版本线下载、质量验证证据与参与共建入口。页面完全静态、零第三方请求，源码与翻译维护说明在 [`site/`](site/README.md)。

[![Server Stasis 多语言项目主页预览](site/assets/preview-desktop.webp)](https://baodgddj.github.io/Server_stasis/)

## 📦 版本与下载

项目同时维护两条清晰的版本线，Release 均附主 Jar、源码 Jar 与 SHA-256 校验文件：

| 版本 | 定位 | 运行 / 构建基线 | 维护位置与下载 |
|---|---|---|---|
| **V1.2.2**（Latest，推荐所有 V1.2.x 用户升级） | 可靠性修复补丁：命令回调确认备份是否被接受；预冻结保存目标可写性探测与 `saveWarnings` 告警。不含新配置键，默认行为兼容；34 项测试、真实 Simple Backups/锁文件回归、双平台 CI 与 Release 验证通过 | 构建基线 NeoForge `21.1.268`；Minecraft `[1.21.1,1.22)`；NeoForge `[21.1.0,)`；JDK 21 | [`main`](https://github.com/BaodgDDJ/Server_stasis/tree/main) · [Release v1.2.2](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.2) |
| **V1.2.1**（上一版本，供回退） | 首个空闲备份版本：可选冻结后命令、版本单一来源；31 项测试。发布后实测发现错命令误计成功与原版保存错误可能被吞，已由 V1.2.2 修复/缓解 | 构建基线 NeoForge `21.1.268`；Minecraft `[1.21.1,1.22)`；NeoForge `[21.1.0,)`；JDK 21 | [Release v1.2.1](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.1) |
| **V1.2.0**（更早稳定版，供回退） | 已验证的 1.2.0 基线：完整资源、23 个单测、双平台 CI 与真实专用服务端冒烟 | 构建基线 NeoForge `21.1.268`；Minecraft `[1.21.1,1.22)`；NeoForge `[21.1.0,)`；JDK 21 | [Release v1.2.0](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.0) |
| **V1.1.0 — Stability Edition**（维护线） | 为希望保持在 V1.1.0 保守基线、同时获得稳定性修订与质量门禁的服主维护 | 构建基线 NeoForge `21.1.194`；Minecraft `[1.21.1]`；NeoForge `[21.1.0,)`；JDK 21 | [`release/1.1.0`](https://github.com/BaodgDDJ/Server_stasis/tree/release/1.1.0) · [Release v1.1.0](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.1.0) |

维护策略：

- **V1.2.x** 是默认开发主线，承载新功能、新依赖基线与持续质量改进。
- **`release/1.1.0`** 保留六轮 Stability Edition 修订与 V1.1.0 的 NeoForge `21.1.194` / Minecraft `1.21.1` 基线，只回移稳定性、兼容性、安全性、测试和构建修复。V1.1.0 的 GitHub Release 明确标记为**非 Latest**，不会取代 V1.2 主线。
- 每个 Release 均附 `serverstasis-<version>.jar`、`serverstasis-<version>-sources.jar`、`serverstasis-<version>.jar.sha256`；运行只安装主 Jar。下载后请用校验文件验证完整性，并为所选基线备份世界与模组列表。
- **V1.2.1 已于 2026-12-25 正式发布**：[PR #4](https://github.com/BaodgDDJ/Server_stasis/pull/4) 经 Ubuntu + Windows CI 全绿后合并到 `main`（`1faad32`），annotated tag `v1.2.1` 触发 Release 工作流成功（[tag run](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770721164)）。GitHub API 的 Latest 为 `v1.2.1`；[线上多语言主页](https://baodgddj.github.io/Server_stasis/) 同步展示 V1.2.1。官方 Release 产物由 Ubuntu CI 构建：主 Jar **1,584,732 字节**，SHA-256 `56b481b7560b587800a8a737f9bad4f61e50434d8bb3886e0c1bf56be6e55b5a`，与 Release 附件 `.sha256` 一致。
- **V1.2.2 已于 2026-12-26 正式发布为 GitHub Latest**：[PR #7](https://github.com/BaodgDDJ/Server_stasis/pull/7) 的 [Build 51872881516](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51872881516) 与 [Deploy website 51872881426](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51872881426) 均成功；合并 `main` `ec61636` 的 [Build 51873039631](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51873039631) 与 [Deploy website 51873039623](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51873039623) 成功。annotated tag `v1.2.2`（对象 `37b9fe2d3d0a837b5129f3286b4d7a9b9f56dda7` → `ec61636`）的 [Build 51873211734](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51873211734) 三 job 全成功，[Release v1.2.2](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.2) 于 2026-12-26 00:50:12 UTC 发布；API `releases/latest` 返回 `v1.2.2`，线上主页同步更新。
- **V1.2.2 官方附件校验**：Ubuntu CI 主 Jar **1,587,025 字节**、SHA-256 `e537209d150694fd26bf171380f120fd092680d0391687abaf104b2af27f5c40`；源码 Jar 1,579,892 字节、SHA-256 `2341e7b1fb0ad40473b29025406627ee74410ef4a07497eb4cafa59b30d69785`。已独立下载 Release 附件：`.sha256` 与主 Jar 实测一致、API digest 一致、ZIP CRC 无损坏、20 条目（12文件+目录）齐全，`version="1.2.2"`、`environment="SERVER"`。官方 Ubuntu 主 Jar 另已在全新独立 NeoForge 专用服务端回跑：真实加载/初始化、自动冻结、Simple Backups `0.065s` 生成431,508字节归档、`backups=1/saveWarnings=0`、停服退出0。
- **V1.2.2 发布标签时的跨 OS 差异（历史）**：发布时 tag 对应的 Windows 工作副本尚未包含后续 LF 属性，两轮重建主 Jar 为 1,587,028 字节 / `4ebf66d6…a8020`、源码 Jar 1,579,973 字节；与官方仅 `en_us.json` 和6个源码文件的 CRLF/LF 差，其余条目语义/CRC相同。已发布资产和 tag 未被改写。
- **后续 main 的跨平台哈希统一**：仓库 `.gitattributes` 为 `src/main/java/**/*.java` 与 `src/main/resources/**/*.json` 固定 `eol=lf`，新检出即使 `core.autocrlf=true` 也得到与 Linux CI 相同的字节。2026-12-26 晚在 Windows 上重新检出这些文件后，连续两轮无缓存清洁构建均得到**与官方完全相同的哈希**：主 Jar `e537209d…f5c40`（1,587,025字节）、源码 Jar `2341e7b1…69785`（1,579,892字节）、`.sha256` 文件亦相同，34/34测试与 `verifyJar` 通过。GitHub 上 PR #9 初始提交 `9fb49d9` 的 [Build 51958611535](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51958611535) Ubuntu、Windows 两 job 全成功；独立下载两个上传 artifact 后，内层主 Jar、源码 Jar、`.sha256` 的 SHA-256 **两平台和官方 v1.2.2 附件三方逐字节一致**。这是仓库卫生/可重现性加固，不改变运行代码或已发布 v1.2.2；已有旧工作副本可能仍保留 CRLF，重新克隆或重新检出受属性管理的文件即可。
- **V1.2.1 发布时为何 Windows Jar 哈希不同**：本机重建的主 Jar 为 1,584,735 字节、哈希 `4143a5e3…ac7c781`。逐条目比较后，唯一差异是 `assets/serverstasis/lang/en_us.json` 在 Windows 工作副本按 CRLF 展开（233 字节），Linux CI 为 LF（228 字节）；其余 11 个文件的解压大小与 CRC 完全相同，两个产物均通过 `verifyJar` 与独立 ZIP 校验。对外分发/校验请以官方 Release 的附件及 `.sha256` 为准；后续 main 的 LF 属性已消除这一类差异。

## v1.2.2 修复了什么

- **备份成功以 Minecraft 回调为准**：`StasisHost.runConsoleCommand` 返回 boolean，生产端用 `CommandResultCallback` 收集该次执行的 `onResult(success, result)`。未知/不完整/被拒绝的命令返回 false，只输出 WARN `rejected by Minecraft`，不递增 `backups`、不启动冷却、不解冻、不计入 failures；之后真正被接受的命令才 `backups++`、更新 `lastBackup` 并启动冷却。异常仍非致命且不启动冷却。`backups` 仍只代表“命令回调确认接受”，不是第三方异步备份完成回执。
- **冻结前的保存风险探测**：`saveBeforeFreeze=true` 时，真实适配器先在服务器世界目录创建临时文件实际写1字节再清理，并尝试以写模式打开 `level.dat` 与存在的 `level.dat_old`（不截断内容）。发现锁、只读、权限或目录不可写时立即 WARN `Pre-freeze save readiness warning`，递增 `saveWarnings`，仍继续尝试保存并冻结。原版 `saveEverything()` 返回 false 或抛异常也递增 `saveWarnings` 并明确警告不要依赖本次保存作为备份。
- **可观测**：`/stasis status` 与 `Stopping` 日志新增 `saveWarnings=<n>`；它独立于 `failures`。探测通过也不是存档完整性或备份的保证，仅是对原版错误可能被吞的提前风险提示。
- **无配置格式变更**：没有新增或重命名 TOML 键，默认值不变；已有1.2.1配置可直接沿用。修复与实测详情见 [CHANGELOG.md](CHANGELOG.md) 与 [TEST_PLAN.md](TEST_PLAN.md)。

## v1.2.1 做了什么（历史）

- **可选空闲备份（默认关闭）**：新增 `backupOnFreeze`、`backupCommand`（默认 `save-all`）与 `backupCooldownSeconds`（默认 `1800` 秒）。只有在本模组完成一次成功的自动冻结（先按 `saveBeforeFreeze` 保存，再进入 `AUTO_FROZEN`）之后，才把配置的命令交给服务端控制台执行，适合接 `save-all` 或备份模组的创建命令。
- **V1.2.1 当时的行为与已知限制（已在 V1.2.2 修复/缓解）**：`lastBackup` 仅在 `runConsoleCommand` 未抛异常时更新；原版 `performPrefixedCommand` 对未知命令只输出错误而不抛异常，V1.2.1 会误把 `backups` 加一并消耗冷却。V1.2.2 已改用 `CommandResultCallback` 判断接受。另原版保存可能吞错，V1.2.2 已增加保存前探测与 `saveWarnings`。
- **运行时版本单一来源**：Gradle 从 `gradle.properties` 的 `mod_version` 生成 `BuildInfo.java`，初始化日志读取 `BuildInfo.VERSION`，不再硬编码版本；`verifyJar` 同时要求 `BuildInfo.class`，单元测试断言生成值与 Gradle 项目版本一致。
- **状态显示更诚实**：玩家活动/离开后的 1 秒保护窗口尚未真正开始倒计时时报告 `ACTIVE`，并清理可能残留的倒计时标记，不再提前显示 `COUNTDOWN`。
- **保留 1.2.0 全部质量资产**：本版直接建立在 `main`（含端口化状态机、原有测试、完整资源、双平台 CI、Pages 工作流与 `site/`）之上，只叠加空闲备份、版本生成与状态显示修正。
- **文档与备份兼容**：`/stasis status` 保留 `currentFrozenSeconds`、`totalFrozenSeconds` 与兼容字段 `frozenSeconds`，仅新增 `backups`；既有配置默认行为不变。

## v1.2.0 基线做了什么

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

1. 从 [GitHub Release v1.2.2](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.2) 下载 `serverstasis-1.2.2.jar`，并用同一 Release 的 `.sha256` 校验（本机构建产物也位于 `build/libs/`）。
2. 将 Jar 放入服务端 `mods/` 目录。
3. 确认服务端使用 Java 21 与兼容的 NeoForge 21.1.x，然后正常启动。
4. 首次启动会生成 `config/serverstasis-common.toml`。

> 只把主 Jar（`serverstasis-1.2.2.jar`）放进 `mods/`；`-sources.jar` 是源码压缩包，不用于运行，`.sha256` 用于校验主 Jar 完整性。

## 工作原理

- 服务器启动后先进入**启动保护期**（`startupGraceSeconds`），保护期内不发起新的自动冻结。
- 保护期结束且连续无人在线达到 `emptyDelaySeconds` 后，可选保存世界，再通过原版 `/tick freeze` 的底层接口冻结游戏刻。
- 冻结成功后，若 `backupOnFreeze=true`、`backupCommand` 非空且距上次**成功**备份已达到 `backupCooldownSeconds`，控制器在同一服务端线程调用 `performPrefixedCommand` 执行配置命令；日志输出命令文本与累计 `backups`，不会自动重试或解冻。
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
| `saveBeforeFreeze` | `true` | 布尔 | 冻结前是否保存世界。V1.2.2 先探测世界目录可写性与 `level.dat`/旧备份文件访问，风险与保存返回失败/异常都递增 `saveWarnings` 并 WARN，不阻断冻结；探测通过不保证保存完整 |
| `respectManualFreeze` | `true` | 布尔 | 是否保留管理员手动冻结；`false` 时接管解除并重新计时 |
| `stateCheckIntervalSeconds` | `10` | `5..3600` | 状态评估周期 |
| `debug` | `false` | 布尔 | 每次评估输出一行状态调试日志 |
| `backupOnFreeze` | `false` | 布尔 | 是否在成功自动冻结后执行空闲备份命令；默认完全关闭，不改变原有行为 |
| `backupCommand` | `save-all` | 字符串 | 服务端控制台命令（不要写开头的 `/`）；空字符串或纯空白表示跳过。必须按具体备份模组版本的完整命令树填写：Simple Backups `1.21-4.0.30` 实测为 `simplebackups backup start`（该版本不识别单独的 `backup start`，也无恢复命令）；Advanced Backups `3.7.1` 有限抽查用 `backup start`（仅配置 `backupCooldownSeconds > 0` 时建议使用，避免与模组自动计划重叠） |
| `backupCooldownSeconds` | `1800` | `0..86400` | 两次 Minecraft 回调确认接受的空闲备份之间的最小秒数；`0` 表示每次成功自动冻结都可尝试；拒绝或异常不重置冷却 |

## 命令

需要权限等级 3（OP）。命令均以 `/stasis` 开头：

| 命令 | 作用 |
|---|---|
| `/stasis status` | 查看状态、冻结所有权、冻结次数、失败次数、回调确认接受的备份次数、保存风险警告次数与冻结时长 |
| `/stasis disable` | 运行时禁用逻辑；解除本模组的冻结，不动外部冻结 |
| `/stasis enable` | 重新启用；禁用期间重置倒计时，确认原因会随返回值/聊天栏给出 |
| `/stasis resume` | 手动解除本模组持有的冻结；外部冻结会返回 `Nothing to resume.` |

`/stasis status` 的主要字段：`state`、`configUnavailable`、`enabled`、`frozen`、`ownsFreeze`、`players`、`freezes`、`failures`、`backups`、`saveWarnings`、`currentFrozenSeconds`、`totalFrozenSeconds`、`frozenSeconds`（为兼容保留，等于累计值）。`backups` 是 Minecraft 命令回调确认接受的次数（不是异步备份完成回执）；`saveWarnings` 是保存目标探测或保存 API 失败告警累计，不并入 `failures`。状态枚举：`STOPPED`、`DISABLED`、`ACTIVE`、`COUNTDOWN`、`AUTO_FROZEN`、`EXTERNAL_FROZEN`、`RETRY_WAIT`。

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
| `./gradlew test` | 运行 34 项 JUnit 5 单元测试：33 个控制器场景 + 1 个生成版本守卫 |
| `./gradlew verifyJar` | 构建并校验主 Jar、生成 `.sha256` |
| `./gradlew clean build` | 清洁构建；`build → check → verifyJar`，测试或产物校验不通过即失败 |

Linux/macOS 使用 `./gradlew`，Windows 使用 `.\gradlew.bat`。构建产物位于 `build/libs/`：

- `serverstasis-1.2.2.jar` — 可安装的模组主 Jar
- `serverstasis-1.2.2-sources.jar` — 源码 Jar
- `serverstasis-1.2.2.jar.sha256` — 主 Jar 的 SHA-256，格式与 `sha256sum -c` 兼容

在 Linux 上可这样验签：

```bash
(cd build/libs && sha256sum -c serverstasis-1.2.2.jar.sha256)
```

`verifyJar` 会检查且仅接受完整产物：文件名必须为 `serverstasis-1.2.2.jar`、大小不低于 1 MB、包含清单与展开后的 `META-INF/neoforge.mods.toml`、`modId="serverstasis"`、`version="1.2.2"`、`environment="SERVER"`、模组入口/配置/控制器/端口/设置/生成的 `BuildInfo.class`、logo 与语言资源；元数据不能残留未展开的 `${...}`。归档关闭时间戳并以可重现顺序写入。

### 本机网络提示（不写入仓库）

若当地网络无法直连 `maven.neoforged.net` / Maven Central，Gradle 可能停在依赖下载。这是网络问题，不是源码错误。请让 Gradle 使用可用代理，或通过本机 Gradle init 脚本把 NeoForged 仓库指向官方 CDN 镜像；不要把本机代理端口或绝对 JDK 路径提交到仓库。IDE 中可把 `java.import.gradle.java.home` 指向 JDK 21，而 Java 语言服务器本身可以继续使用新版 JDK。

## 持续集成与发布

[`.github/workflows/build.yml`](.github/workflows/build.yml)：

- `push`、`pull_request`、手动 `workflow_dispatch` 触发。
- `build` 矩阵：`ubuntu-latest`、`windows-latest`，使用 Temurin JDK 21 与 `gradle/actions/setup-gradle`，执行 `clean build`（包含单元测试与 Jar 校验）。
- 成功时上传 Jar、源码 Jar 与校验和，保留 30 天；失败时额外上传测试与构建报告，保留 7 天。
- 推送 `v*` 标签且两个平台都成功后，`release` 任务校验 `v${GITHUB_REF_NAME}` 等于 `gradle.properties` 的 `mod_version`，用内置 `GITHUB_TOKEN` 创建 GitHub Release 并附加 Linux 产物。
- **V1.2.1 实际运行**：PR #4 的 [Build 51770184803](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770184803) Ubuntu + Windows 均成功；合并提交 `1faad32` 的 main [Build 51770493237](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770493237) 成功；annotated tag 对象 `ce9a6cf`（解引用到 `1faad32`）的 [Build 51770721164](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770721164) 三个 job 均成功并发布 Release。已下载官方附件独立校验：`.sha256` 与主 Jar 哈希一致，ZIP CRC 完好，`META-INF`、所有类、logo 与语言资源齐全。

## 多 Agent 协作与风险控制

项目内置 [ServerStasis 构建验证 Skill](.github/skills/serverstasis-build-verification/SKILL.md)，用于构建、CI、发布和多 Agent 交接时统一证据口径。

提交拉取请求前请使用 [PR 模板](.github/PULL_REQUEST_TEMPLATE.md)，并按 [风险与交接管理](RISK_MANAGEMENT.md) 记录责任人、证据、剩余风险、阻断项和回滚点。不得把“未尝试”“权限拒绝”“本地通过”“CI通过”“专用服务端通过”和“生产客户端验证通过”混为一谈。

发布新版本时：只需更新 `gradle.properties` 的 `mod_version`（模组元数据、`BuildInfo` 运行日志、Jar/源码 Jar 名称和校验门禁全部自动跟随）、更新文档、运行 `clean build`、提交、打签名标签并推送：

```bash
git tag -a v1.2.2 -m "Server Stasis 1.2.2"
git push origin main --follow-tags   # 或推送修复分支并合并后打标签
```

标签名必须为 `v<mod_version>`，例如 `v1.2.2`。V1.2.2 已按此流程推送 annotated tag 并成功发布；官方附件由 Ubuntu 标签运行构建并已独立校验。

## 测试范围与已知边界

- **已由单元测试覆盖（V1.2.2：34 项 = `StasisControllerTest` 33 + `BuildInfoTest` 1）**：在 V1.2.1 的31项基础上新增3项——回调拒绝备份命令不计备份、不递增 failures、不启动冷却，且之后被接受时可在冷却窗口内正常备份；`probeSaveTargets` 返回问题或抛异常均不阻断冻结且仍尝试实际保存、`saveWarnings=1`。原保存返回 false/抛异常测试也断言 `saveWarnings=1`；既有31项继续通过。
- **V1.2.2 真实回归（2026-12-26，独立 NeoForge 21.1.268，Simple Backups 4.0.30）**：本机 V1.2.2 Jar 08:37:56 执行错误 `backup start`，日志 WARN `rejected by Minecraft`，RCON status `AUTO_FROZEN, freezes=1, failures=0, backups=0, saveWarnings=0`，归档0份；热改正确 `simplebackups backup start` 后08:38:11第二次冻结被接受并启动冷却，SimpleBackups `Backup completed in 0.060s`，生成396,362字节归档，status `freezes=2, backups=1`；08:38:32第三次冻结在冷却内仍 `freezes=3, backups=1`，归档仍仅1份。真实锁定 `world/level.dat` 时08:39:15提前 WARN `level.dat write probe failed (FileSystemException...)`，原版随后仍报保存重命名失败，控制器照常冻结，status `freezes=1, failures=0, backups=0, saveWarnings=1`，探针临时文件0残留；锁释放后 stop 正常退出。日志 `work/v122-*.log`。V1.2.2 的最终 CI/Release 证据在发布后补记。
- **V1.2.2 远端验收（2026-12-26）**：PR #7 双平台 Build 与站点校验成功、merge `ec61636` main Build/Deploy Pages 成功、tag `v1.2.2` Build 三 job 成功。官方主 Jar 1,587,025 字节 / `e537209d…f5c40`，`.sha256` 内容与其一致；源码 Jar `2341e7b1…69785`。六语言页面线上 HTTP 200，内容与本地生成页一致；真实浏览器打开线上页确认 `v1.2.2`、34/34、所有下载/校验/说明链接指向 v1.2.2 且无旧版残留。
- **V1.2.2 发布后追加实测（2026-12-26 晚）**：① 官方 Ubuntu CI 主 Jar 在全新独立 NeoForge21.1.268 服务器 + Simple Backups 4.0.30 中回跑，ModDiscoverer发现成品、`Server Stasis 1.2.2 initialized.`、冻结并 `accepted by Minecraft`、SimpleBackups `Backup completed in 0.065s (421.4 KB | 421.4 KB)`，生成431,508字节归档（SHA-256 `9d25f36e…d618716`），RCON status `AUTO_FROZEN, freezes=1, failures=0, backups=1, saveWarnings=0`，stop退出0。② 官方同款 Jar（`backupCooldownSeconds=0`）完成连续12次真实自动冻结/解冻循环与 Simple Backups FULL 归档，保留策略 `backupsToKeep=10`：状态累计 `freezes=12, failures=0, backups=12, saveWarnings=0`，归档旋转后保留10份；详细逐轮证据见 [TEST_PLAN.md](TEST_PLAN.md)。③ 见上方 LF 属性：Windows 两轮重建现已与官方主/源码 Jar 哈希逐字节一致。
- **第二款备份模组有限抽查（Advanced Backups 3.7.1）**：Modrinth `advanced-backups`（项目 `Jrmoreqs`），`AdvancedBackups-neoforge-1.21-3.7.1.jar`，BSD-3-Clause，SHA1/SHA512与发布API一致，SHA-256 `50a3699f…f496be`。官方 V1.2.2 + 该模组在独立NeoForge21.1.268加载成功；`/help backup` 显示命令 `/backup start`。配置 `backupCommand="backup start"` 与3600秒冷却后，第二次冻结被Stasis回调确认接受（`backups=1`），Advanced Backups实际生成339,574字节 `backup_2026-12-26_22-03-36-full.zip`（差分链首次full，13条目、ZIP CRC正常、含manifest）；第三次冻结冷却内保持 `freezes=3, backups=1`，仅1归档，stop退出0，无ERROR/FATAL。**仅验证加载、触发、首次full归档与冷却**；未验证后续增量、恢复工具或长期共存；此模组是独立异步备份，`backups` 仍不是完成回执。日志 `work/abackups-3.7.1-*.log`。
- **已由远端 CI 与正式 Release 验证（2026-12-25）**：PR #4、合并后的 main、标签 `v1.2.1` 三次工作流均成功；Ubuntu 与 Windows 两条矩阵都执行了 `clean build --no-daemon`（含 31 项测试与 `verifyJar`）。正式 Release 的 3 个附件均上传成功且 GitHub API `releases/latest` 返回 `v1.2.1`。官方 Ubuntu 主 Jar 为 1,584,732 字节 / `56b481b7…e55b5a`；本机 Windows 重建为 1,584,735 字节 / `4143a5e3…ac7c781`，逐条目仅 `en_us.json` 的 CRLF/LF 长度差（233/228 字节），其余 11 个文件 CRC 全部一致；这不是行为或代码差异，校验时以所下载平台/Release 的 `.sha256` 为准。
- **已在真实专用服务端冒烟（无客户端，2026-12-25）**：以 JDK 21 启动 NeoForge `21.1.268` Dedicated Server（`runServer`，真实事件链与世界），模组加载并初始化 `1.2.1`；空服经倒计时后自动冻结，日志出现真实服务端 `say` 标记，随后 `/stasis status` 返回 `AUTO_FROZEN, freezes=1, backups=1`；管理员外部 `/tick unfreeze` 被检测为外部解冻并清理所有权，随后第二次自动冻结 `freezes=2` 但仍在 3600 秒冷却内，`backups` 保持 `1`；RCON `stop` 优雅停服、保存全部维度、零失败计数。主进程退出码 0，端口无残留。
- **发布后补测——官方附件独立安装（2026-12-25 晚）**：把官方 Release 主 Jar `serverstasis-1.2.1.jar`（SHA-256 `56b481…e55b5a`）作为唯一模组放进用 NeoForge `21.1.268` installer 新建的独立专用服务端 `mods/`。真实 ModDiscoverer 发现该 Jar，日志 `Server Stasis 1.2.1 initialized.`，空服自动冻结并由备份钩子触发原版 `say` 标记；RCON status `AUTO_FROZEN, freezes=1, failures=0, backups=1`，stop 保存正常退出（exit0，0 ERROR/FATAL）。日志 `work/v121-standalone-runserver.log`。**T2/T4c 等真实客户端登录仍未测。**
- **发布后补测——Simple Backups 真实创建、冷却与手动恢复**：使用 Modrinth `simple-backups` `1.21-4.0.30`（NeoForge、Apache-2.0，SHA-512 与发布页一致）。真实命令为 `/simplebackups backup start`；V1.2.1 自动冻结钩子触发后其日志 `Backup started...`→`Backup completed in 0.056s`，生成 414,780 字节 `world_2026-12-25_21-09-35.zip`（SHA-256 `18fa66…6159`，15条目 ZIP CRC 正常）；状态 `freezes=1, backups=1`，冷却内二次冻结仍仅一个归档。把原 `world` 移走后解压归档中的14个 world 文件到新目录，真实 NeoForge 成功 `Preparing level "world"`→`Done (3.084s)!`→优雅停服，0 ERROR。恢复是标准 ZIP 手动提取，不是该模组自动恢复；未验证其他备份模组。
- **V1.2.1 的已知真实限制（发布后实测发现；V1.2.2 已修复/缓解，未事后替换 v1.2.1 二进制）**：① V1.2.1 会把未知/不完整命令误计为备份成功并消耗冷却；V1.2.2 改用 `CommandResultCallback`，拒绝不计成功且不耗冷却。配置时仍须核对模组命令树。② 锁定 `level.dat` 时原版保存报重命名失败却可能让 `saveEverything` 返回 true；V1.2.2 保存前探测可提前 WARN 并显示 `saveWarnings`，但探测通过不保证保存/备份完整，锁释放后停服写盘成功。真实磁盘健康与独立备份仍需自行监控。③ 损坏 TOML 启动时此环境 NeoForge 自动留档 `.bak` 并重建默认配置后启动，非控制器拦截。
- **仍未做的实机回归**：真实客户端登录后的自动恢复（T2/T4c）、真实磁盘写满或硬件故障、真实玩家快速进出事件（T10）、完整冻结行为矩阵的客户端侧（T14）、与 200+ 模组共存及长期生产运行（T13）。单测通过伪主机/伪时钟驱动同一状态机；独立安装冒烟与单款备份模组实测也不等同于生产服全量验证。详细时间线、哈希、日志名与限制见 [TEST_PLAN.md](TEST_PLAN.md) 与 [CHANGELOG.md](CHANGELOG.md)。
- 1.1.0 / 1.2.0 / 1.2.1 CHANGELOG 中列出的行为约定继续保留；V1.2.2 不新增配置键、不更改默认冻结策略。

## 项目结构

```text
.github/workflows/build.yml   # 双平台 CI + 标签发布
.github/workflows/pages.yml   # 多语言站点校验与 GitHub Pages 部署
site/                         # 六语言静态主页、字典、生成器与站点说明
gradle/wrapper/               # 固定版本且带校验的 Wrapper
src/main/java/...             # 模组入口、配置、控制器、主机端口/设置快照
src/main/resources/           # logo 与语言资源
src/main/templates/           # 展开版本属性的 mod 元数据模板
src/test/java/...             # JUnit 5 控制器测试 + BuildInfo 版本守卫
build.gradle                  # 构建、测试、可重现归档、verifyJar
gradle.properties             # 版本单一来源；NeoForge/Minecraft 基线
TEST_PLAN.md / CHANGELOG.md   # 测试计划与版本记录
```

## 许可与致谢

- 原作者：**Hrodebert81**；本项目为其 Server Stasis 的衍生修订版。
- 许可证：[MIT](LICENSE.txt)。
- 仓库：<https://github.com/BaodgDDJ/Server_stasis>。
