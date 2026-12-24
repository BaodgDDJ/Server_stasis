# Server Stasis 1.1.0 — Stability Edition

> 无人在线时让世界“冬眠”，玩家回来时立刻恢复运转。
>
> 本文件位于 **`release/1.1.0` 维护分支**；本分支是 V1.1.0 稳定线，不代表默认分支的最新功能版本。

**当前最新正式版：[Server Stasis 1.2.0](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.0)**（默认 `main`，NeoForge `21.1.268` 构建基线）。

## 版本定位

| 版本 | 定位 | 运行/构建基线 | 维护位置 |
|---|---|---|---|
| **[V1.2.0](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.0)** | 最新正式版，推荐新部署 | 构建基线 NeoForge `21.1.268`，Minecraft `[1.21.1,1.22)`，JDK 21 | `main` |
| **[V1.1.0](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.1.0)** | Stability Edition 维护线，保守依赖基线 | 构建基线 NeoForge `21.1.194`，Minecraft `[1.21.1]`，JDK 21 | `release/1.1.0` |

V1.1.0 只接收兼容性修复、安全修复、稳定性修订和构建/测试门禁回移；新功能与新依赖基线在 V1.2.x 主线开发。V1.1.0 的 GitHub Release 会显式标记为非 Latest，避免误取代 V1.2.0。

## 本维护版包含什么

- 基于 Hrodebert81 的 Server Stasis 1.0.0（MIT License）及 V1.1.0「Stability Edition」的完整六轮稳定性修订（A–T）：空服倒计时、玩家活动宽限、外部冻结策略与状态显示、启动保护期、配置不可变快照、失败退避、命令返回值、冻结时长统计等。
- 从 V1.2.0 回移的维护性改进：`StasisHost` / `StasisSettings` 可测试边界、注入时钟与配置源；修复 `onServerStopped` 注销错误对象的问题（实际注册的是 `ServerStasis` 实例）。
- 回移的质量基础设施：23 个 JUnit 5 单元测试、`verifyJar`、SHA-256 校验和、源码 Jar、可重现归档、Ubuntu + Windows CI、标签发布说明。
- 保持 V1.1.0 保守基线：Gradle Wrapper `8.14.3`（固定官方 SHA-256）、Java 21、NeoForge `21.1.194`、Minecraft `1.21.1`、`mod_version=1.1.0`。不会把 V1.2.0 的 NeoForge `21.1.268` 基线强加到 V1.1.0。

## 环境要求与安装

| 用途 | 要求 |
|---|---|
| 运行模组 | Minecraft `1.21.1`，NeoForge `21.1.0+`（依赖声明；构建基线 `21.1.194`），Java 21 |
| 本地构建 | JDK 21；使用项目 Wrapper `8.14.3`，无需全局 Gradle |
| 安装位置 | 仅服务端；客户端无需安装 |

1. 从 [V1.1.0 Release](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.1.0) 下载 `serverstasis-1.1.0.jar` 与 `serverstasis-1.1.0.jar.sha256`。
2. 校验后只把主 Jar 放入服务端 `mods/`；`serverstasis-1.1.0-sources.jar` 仅用于审阅/调试，不用于运行。
3. 确认服务端为 Java 21 与兼容的 NeoForge 21.1.x，正常启动；首次启动生成 `config/serverstasis-common.toml`。
4. 如使用较新的 NeoForge 基线或需要 Minecraft `1.22` 范围声明，请改用 [V1.2.0](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.0)。

## 工作原理

- 服务器启动后先进入启动保护期（`startupGraceSeconds`），期间不发起新的自动冻结。
- 保护期结束且连续无人在线达到 `emptyDelaySeconds` 后，可选保存世界，再通过原版 `/tick freeze` 的底层接口冻结游戏刻。
- 最后一名玩家退出时重置倒计时；玩家登录时立即解除本模组自己持有的冻结，即使配置已改为禁用。
- 模组只解除自己造成的冻结。管理员手动 `/tick freeze` 默认被尊重，显示 `EXTERNAL_FROZEN` 且不计入模组冻结统计。
- `respectManualFreeze=false` 时接管并解除外部冻结（无论是否有人在线），随后从零点重新开始空服倒计时。
- 配置按完整快照读取：运行中读取失败保留上一组有效值并令 `configUnavailable=true`；从未成功读取则保持安全禁用。该保护只覆盖控制器读取，不能拦截 NeoForge 启动阶段解析损坏 TOML 的失败。

## 配置

文件：`config/serverstasis-common.toml`（COMMON；多数项按检查周期热读取）。

| 配置项 | 默认值 | 范围 | 说明 |
|---|---:|---:|---|
| `enabled` | `true` | 布尔 | 总开关 |
| `emptyDelaySeconds` | `60` | `0..86400` | 空服多久后冻结；`0` 立即冻结并跳过倒计时日志 |
| `startupGraceSeconds` | `120` | `0..86400` | 开服保护期，期间不发起新冻结；已有冻结的恢复/同步照常 |
| `retryDelaySeconds` | `30` | `1..3600` | 失败后的退避时间 |
| `saveBeforeFreeze` | `true` | 布尔 | 冻结前保存；返回失败或抛异常只警告，不阻断冻结 |
| `respectManualFreeze` | `true` | 布尔 | 保留管理员手动冻结；`false` 时接管解除并重新计时 |
| `stateCheckIntervalSeconds` | `10` | `5..3600` | 状态评估周期 |
| `debug` | `false` | 布尔 | 每次评估输出一行状态调试日志 |

## 命令

需要权限等级 3（OP），前缀 `/stasis`：

| 命令 | 作用 |
|---|---|
| `/stasis status` | 查看状态、所有权、冻结/失败次数与冻结时长 |
| `/stasis disable` | 运行时禁用逻辑；解除本模组的冻结，不动外部冻结 |
| `/stasis enable` | 重新启用；禁用期间重置倒计时，并按情况返回原因 |
| `/stasis resume` | 手动解除本模组持有的冻结；外部冻结返回 `Nothing to resume.` |

状态枚举：`STOPPED`、`DISABLED`、`ACTIVE`、`COUNTDOWN`、`AUTO_FROZEN`、`EXTERNAL_FROZEN`、`RETRY_WAIT`。`frozenSeconds` 为兼容字段，等于 `totalFrozenSeconds`；`currentFrozenSeconds` 为当前时段。

## 从源码构建与测试

Windows PowerShell：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-21.0.13.103-hotspot'  # 换成你的 JDK 21
.\gradlew.bat clean build --console=plain
```

Linux / macOS / Git Bash：

```bash
export JAVA_HOME=/path/to/jdk-21
./gradlew clean build --console=plain
```

| 命令 | 说明 |
|---|---|
| `./gradlew test` | 运行 23 个 JUnit 5 控制器测试（无需启动 Minecraft） |
| `./gradlew verifyJar` | 构建并校验主 Jar、生成 `.sha256` |
| `./gradlew clean build` | 清洁构建：`build → check → verifyJar`，测试或产物校验失败即失败 |

产物在 `build/libs/`：

- `serverstasis-1.1.0.jar` — 可安装的模组主 Jar
- `serverstasis-1.1.0-sources.jar` — 源码 Jar
- `serverstasis-1.1.0.jar.sha256` — 与 `sha256sum -c` 兼容的校验文件

`verifyJar` 验证文件名、大小、ZIP 可读性、必需条目（Manifest、展开后的 `META-INF/neoforge.mods.toml`、入口/配置/控制器/端口/设置类、logo、语言文件）、`version="1.1.0"`、`environment="SERVER"`、NeoForge/Minecraft 依赖声明；残留 `${...}` 会失败。归档关闭时间戳并按稳定顺序写入；同一环境两次独立清洁构建应得到相同哈希。

### 本机网络提示（不写入仓库）

若当地网络无法直连 `maven.neoforged.net` / Maven Central，Gradle 可能停在依赖下载；请让 Gradle 使用可用代理，或在 IDE 外的本机 Gradle init 脚本里将 NeoForged 仓库指向官方 CDN 镜像。不要把本机代理端口或绝对 JDK 路径提交到仓库。GitHub Actions 使用标准托管网络，无需这些本机绕行。

## 维护流程与发布

- 维护分支：`release/1.1.0`。拉取请求以此分支为目标时使用 [PR 模板](.github/PULL_REQUEST_TEMPLATE.md)，并按 [风险与交接管理](RISK_MANAGEMENT.md) 记录责任、证据、剩余风险与回滚点。
- 构建/发布/多 Agent 交接使用 [ServerStasis 构建验证 Skill](.github/skills/serverstasis-build-verification/SKILL.md)，严格区分“未尝试、失败、本地通过、CI 通过、专用服务端通过、生产客户端通过”。
- 维护补丁版本时：更新 `gradle.properties` 的 `mod_version`、`ServerStasis` 初始化日志和版本文档，新增 `.github/release-notes/v<version>.md`，运行 `clean build`，打签名标签 `v<mod_version>` 并推送。不要在本分支更改 NeoForge/Minecraft 基线；需要新基线请向 `main` 提 PR。

[`.github/workflows/build.yml`](.github/workflows/build.yml)：

- 每次推送到维护分支与 PR 都运行 Ubuntu、Windows 矩阵：JDK 21、Gradle Wrapper、`clean build`（包含 23 项单测与 Jar 校验）。
- 成功上传主 Jar/源码 Jar/校验和保留 30 天；失败上传测试与构建报告保留 7 天。
- 推送 `v*` 标签且双平台成功后，release job 校验 `v${GITHUB_REF_NAME} == v<mod_version>`，读取 `.github/release-notes/<tag>.md`，使用 `gh release create --latest=false --verify-tag` 发布并上传 Linux 产物。**V1.1.0 不会抢走 V1.2.0 的 Latest。**

## 测试范围与已知边界

- **单元测试覆盖**：23 个确定性场景，涵盖零延迟/保护期、倒计时、登录解除自有冻结、冻结时长累计、外部冻结 `respectManualFreeze` 开关与有人/空服分支、禁用/启用/重复启用、配置首次失败/旧快照/恢复、保存失败/异常、冻结失败退避重试、快速进出宽限、外部解冻清理、冻结中增大保护期、命令边界、停止异常清理等。
- **真实环境结论以本分支 [TEST_PLAN.md](TEST_PLAN.md) 的实测记录为准**：未实际执行的客户端登录、真实存档 I/O 故障、真实玩家事件、损坏 TOML、与 200+ 模组共存等不会标记为通过。
- 回移 U/V 与测试基础设施不改变 V1.1.0 的配置键、命令、状态语义与依赖基线；专用服务端验证目标使用本分支的 `NeoForge 21.1.194`，不拿 V1.2.0 的 `21.1.268` 结果冒充。

## 项目结构

```text
.github/workflows/build.yml       # Ubuntu + Windows CI；标签发布（不标记 Latest）
.github/release-notes/v1.1.0.md   # 维护发布说明
.github/skills/...                # 构建验证与交接规范
gradle/wrapper/                   # 固定 Gradle 8.14.3 + 官方校验和
src/main/java/...                 # 模组入口、配置、控制器、端口/设置快照
src/main/resources/               # logo 与语言资源
src/main/templates/               # 展开版本属性的 NeoForge 元数据模板
src/test/java/...                 # JUnit 5 控制器测试
build.gradle                      # 可重现归档、测试、verifyJar
RISK_MANAGEMENT.md                # 风险、停止条件、证据留存与交接
```

## 许可与致谢

- 原作者：**Hrodebert81**；本项目为其 Server Stasis 的衍生修订版。
- 许可证：[MIT](LICENSE.txt)。
- 仓库：<https://github.com/BaodgDDJ/Server_stasis>，维护分支 `release/1.1.0`。
