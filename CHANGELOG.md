# Server Stasis 更新日志

本文件记录 Server Stasis 1.1.0「Stability Edition」在 `release/1.1.0` 维护分支的进展。最新功能版本 V1.2.0 的变更见默认分支 `main`。
上游基线：Server Stasis 1.0.0（作者 Hrodebert81，MIT 许可）。

---

## 2026-12-24 · V1.1.0 Stability Edition 维护重建（当前）

**状态：本地清洁构建、23 个单元测试、主 Jar 校验与真实 NeoForge 21.1.194 专用服务端冒烟通过；发布与 CI 结果见本提交对应标签的 Actions / Release。**

### 维护目标与版本边界

此前 GitHub 只有 V1.2.0 的 Release；V1.1.0 的六轮稳定性修订只在本地工作副本中，且本地旧的 `serverstasis-1.1.0.jar`（1,580,583 字节，SHA-256 `189b6d42…`）无法追溯到可重现的提交/CI/校验和。本次建立独立的 `release/1.1.0` 维护分支，让 V1.1.0 可下载、可验证、可继续接受维护补丁，同时不把 V1.2.0 的依赖基线强加给旧版：

| 项目 | V1.1.0 维护线（本分支） | V1.2.0 主线（`main`） |
|---|---|---|
| `mod_version` | `1.1.0` | `1.2.0` |
| 构建基线 NeoForge | `21.1.194` | `21.1.268` |
| Minecraft 依赖范围 | `[1.21.1]` | `[1.21.1,1.22)` |
| NeoForge 依赖范围 | `[21.1.0,)` | `[21.1.0,)` |
| Gradle / Java | Wrapper `8.14.3`（官方 SHA-256 校验）/ 21 | 相同 |
| 定位 | Stability Edition 维护线：只收稳定性/兼容性/安全/质量回移 | 最新正式版，可接收新功能与新依赖基线 |

### 本维护版内容

- 保留 V1.1.0 六轮稳定性修订 A–T：玩家活动宽限、外部冻结检测/退出、释放引用、安全日志、配置快照、启动保护期、外部冻结策略统一、禁启用/状态/时长字段等。
- 回移 Round 7 维护性改进：`StasisHost` / `StasisSettings` 端口、注入时钟/配置源使状态机可在普通 JVM 上确定性测试；修复 `onServerStopped` 注销未注册控制器而非实际注册的 `ServerStasis` 实例的缺陷。
- 回移 V1.2.0 的质量门禁：23 个 JUnit 5 测试、`verifyJar`（文件名、大小、必需类/资源、展开元数据、版本 `1.1.0`、`environment="SERVER"`、NeoForge/Minecraft 依赖声明）、SHA-256、源码 Jar、固定归档时间戳/顺序。
- CI：Ubuntu + Windows 矩阵构建；失败上传报告；匹配的 `v*` 标签发布 Release。维护线的 `release` job 使用 `gh release create --latest=false --verify-tag` + `.github/release-notes/<tag>.md`，**V1.1.0 作为较早版本发布但不会抢走 V1.2.0 的 Latest 标识**。
- 保留并提交风险与交接治理文档：`RISK_MANAGEMENT.md`、PR 模板、构建验证 Skill；在默认分支同步建立版本索引。

### 本地构建与产物验证（2026-12-24）

- 环境：Windows 11，Microsoft JDK `21.0.13.1+2-LTS`，Gradle Wrapper `8.14.3`，NeoForge `21.1.194`，Minecraft `1.21.1`。
- 命令：`gradlew.bat clean build --no-build-cache --rerun-tasks --console=plain`（本机网络绕行仅为临时 Gradle init 脚本 + 本机代理，不写入仓库）。
- 结果：`BUILD SUCCESSFUL`；**23 / 23 单元测试 PASSED**；`verifyJar` 通过；主 Jar `serverstasis-1.1.0.jar` **1,582,675 字节**，SHA-256 `41c03a1484ce062f27099e41dc967a84ce68c72e543f24f79a8cdc3479924f1c`；通过 `zipfile` 独立检查 ZIP 完整性、元数据版本 `1.1.0`、`versionRange="[1.21.1]"` 与 `versionRange="[21.1.0,)"`；清单 `Implementation-Version: 1.1.0`。
- 附加产物：`serverstasis-1.1.0-sources.jar`、`serverstasis-1.1.0.jar.sha256`。官方 Release 由 CI 从同一提交重新构建，下载时以 Release 附件的 `.sha256` 为准（Linux 与 Windows 归档可能因签出换行符有少量字节差）。
- 旧本地 Jar 保留在原处仅作历史对照，不替代本维护版的重建产物与官方附件。

### 真实专用服务端冒烟（2026-12-24，本维护版）

- 环境：`gradlew.bat runServer` 启动真实 NeoForge **21.1.194** / Minecraft 1.21.1 Dedicated Server，JDK 21；隔离 `run/`（忽略目录），仅本机 RCON。配置 `startupGraceSeconds=8`、`emptyDelaySeconds=8`、`stateCheckIntervalSeconds=5`、`debug=true`。
- 模组真实加载：`NeoForge mod loading, version 21.1.194`；`[ServerStasis] Server Stasis 1.1.0 (maintenance) initialized.`；`Controller started.`
- 自动冻结：`19:47:31.795 Server empty, freezing in 8 seconds.` → `19:47:41.942 World frozen. Total freezes=1.`（真实保存世界）。
- **T1 通过**：冻结后仍收到 `ServerTickEvent.Post`，在 `19:47:46.892`、`19:47:51.893`、`19:47:56.942` 持续输出 `state=AUTO_FROZEN, frozen=true, ownsFreeze=true`。
- RCON `stasis status`：19:47:52 `currentFrozenSeconds=10,totalFrozenSeconds=10,freezes=1`；19:47:55 `13`；19:47:57 `15`，实时递增正确。
- 命令：`stasis resume` → `World resumed.` / `World resumed after 15 seconds.`，状态 `ACTIVE, frozen=false, ownsFreeze=false, current=0,total=15`；`stasis disable` → `DISABLED, enabled=false, frozen=false`；`stasis enable` → `ACTIVE, enabled=true`，累计仍保留。
- 优雅停服：RCON `stop` 输出 `Stopping. Freezes=1, failures=0.`，保存世界并退出；全程无 `[Server thread/ERROR|FATAL]`、tick 异常或崩溃报告；结束后无残留服务端进程/端口。
- 证据日志：本机 `work/v110-maintenance-runtime-evidence.log`（不提交）。真实客户端登录、真实存档 I/O 故障、损坏 TOML、真实玩家快速进出、完整客户端矩阵与 200+ 模组共存仍未执行，不标记为通过；详见本分支 `TEST_PLAN.md`。

---

## 2026-12-23 · 阶段 6：第六轮审查修正合入（V1.1.0 历史）

**状态：源码已落盘，待编译验证与实测**

审查重点：冻结所有权、手动冻结行为矩阵、配置热重载、状态一致性。

### 已合入的修正

| 编号 | 优先级 | 内容 | 位置 |
|---|---|---|---|
| O | P1 | 新增 `handleExternalFreeze()`，空服与有人在线共用同一套外部冻结策略；新增 `EXTERNAL_FROZEN` 状态，外部冻结不再显示为 `AUTO_FROZEN` | `StasisController.reconcile()` / `playerJoined()` |
| P | P1 | 新增 `resetCountdown()` 统一清理 `emptySince` 与 `countdownActive`，禁用/启用/登录/外部冻结解除均走同一入口 | `StasisController` |
| Q | P1 | 启动保护期只阻止发起新的自动冻结，不再阻止已有冻结的恢复与状态同步 | `StasisController.reconcile()` |
| R | P2 | 配置改为一次性读入不可变快照 `Settings`；读取失败保留本次运行的上次有效值，从未成功加载时按禁用处理（`SAFE`） | `StasisController.refreshConfig()` |
| S | P2 | `enable()` 区分未运行/配置禁用/已启用/启用成功；`status()` 与 `reconcile()` 增加未运行保护；`stopping()`/`stop()` 用 `finally` 清理时间戳与引用 | `StasisController` |
| T | P2 | `status()` 新增 `configUnavailable`、`currentFrozenSeconds`、`totalFrozenSeconds`，旧 `frozenSeconds` 改为含当前时段的累计值 | `StasisController.status()` |

### 行为变更说明

- `respectManualFreeze=false` 时，无论服务器是否有人，模组都会解除外部冻结并重新开始空服倒计时。
- `respectManualFreeze=true` 时，外部冻结显示为 `EXTERNAL_FROZEN`，不计入本模组的冻结时长。
- 模组被禁用时不干预外部冻结，只解除自己造成的冻结。
- 配置读取异常时不再回退到「默认启用」，而是保留上次有效配置；从未加载成功则保持禁用。
- 注意：该保护只覆盖控制器内的读取，无法拦截 NeoForge 在启动阶段解析损坏 TOML 的失败。

### 未合入

- 无。第五轮遗留的 4 项 P2 已在本轮一并处理。

---

## 2026-12-23 · 阶段 5：第五轮审查修正合入

**状态：源码已落盘，待编译验证与实测**

审查重点：第四轮修正是否引入新问题、极端时序下的状态机行为。

### 已合入的修正

| 编号 | 优先级 | 内容 | 位置 |
|---|---|---|---|
| M | P0 | `respectManualFreeze=false` 解除外部冻结后重置 `emptySince` 与 `countdownActive`，避免下一次评估立即重新冻结 | `StasisController.reconcile()` |
| N | P1 | `playerJoined()` 把解除自身冻结的逻辑移到 `isEnabled()` 检查之前，配置里 `enabled=false` 时玩家仍能进入已冻结的世界 | `StasisController.playerJoined()` |

### 未合入（P2，待定）

- `status()` 在 `server == null` 时仍会输出 `enabled=true`，建议早返回
- `enable()` 缺 `running` 检查，与 `disable()`/`resume()` 不一致
- `stop()` 未重置 `startedAt` / `lastPlayerActivity` 等时间戳字段
- `reconcile()` 缺 `server == null` 防御

---

## 2026-12-23 · 阶段 4：第四轮审查修正合入

**状态：源码已落盘，待编译验证与实测**

审查重点：配置热重载、异常路径覆盖。

### 已合入的修正

| 编号 | 优先级 | 内容 | 位置 |
|---|---|---|---|
| F | P0 | 新增 `cfgBool`/`cfgInt` 安全读取包装，`ModConfigSpec.get()` 在配置未加载时抛 `IllegalStateException` 不再导致 tick 崩溃 | `StasisController` 全部配置读取点 |
| G | P0 | `recordFailure()` 整体包 try-catch，异常处理路径自身不再抛异常 | `StasisController.recordFailure()` |
| H | P1 | `STARTUP_GRACE_SECONDS`、`RESPECT_MANUAL_FREEZE`、`STATE_CHECK_INTERVAL_SECONDS`、`DEBUG` 四个配置项接线生效 | `StasisController.tick()` / `reconcile()` |
| I | P1 | `saveEverything()` 抛异常时捕获并继续冻结 | `StasisController.freezeWorld()` |
| J | P1 | `disable()`/`resume()` 增加 `running`/`server` 空检查，避免未启动时 NPE | `StasisController.disable()` / `resume()` |
| K | P2 | `playerJoined()` 重置 `emptySince`，避免倒计时被跳过 | `StasisController.playerJoined()` |
| L | P2 | `finishFreeze()` 增加 `server == null` 保护 | `StasisController.finishFreeze()` |

### 行为变更说明

- `stateCheckIntervalSeconds` 默认 10 秒，`tick()` 不再硬编码 1 秒。
- `startupGraceSeconds` 默认 120 秒，开服后该时段内不冻结。
- `respectManualFreeze` 为 true 时保留管理员手动 `/tick freeze`；为 false 时模组接管并解除外部冻结。
- `debug` 为 true 时每次状态评估输出一行 debug 日志。

---

## 2026-12-23 · 阶段 3：第三轮审查修正合入

**状态：源码已落盘，待编译验证与实测**

### 已合入的修正（并发 / 内存方向）

| 编号 | 内容 | 位置 |
|---|---|---|
| A | 新增 `lastPlayerActivity` 玩家活动宽限窗口，规避同一 tick 内事件顺序导致的冻结/解冻抖动 | `StasisController.playerJoined()` / `reconcile()` |
| B | 外部解冻检测前移到 `lastLeaveTime` 守卫之前，避免 `ownsFreeze` 标记残留 | `StasisController.reconcile()` |
| C | `stopping()` 中提前释放 `server` 引用，让 `ServerLevel`/`PlayerList`/`ChunkMap` 对象图可回收 | `StasisController.stopping()` |
| D | `recordFailure()` 只记录异常类名与消息，不再把异常对象交给日志框架 | `StasisController.recordFailure()` |
| E | 构造器先 `unregister` 再 `register`，`stop()` 中 `unregister`，防止重复注册 | `ServerStasis` 构造器 / `StasisController.stop()` |

### 同步合入的第二轮修正（编译 / 运行阻断项）

1. `@Mod` 注解去掉不存在的 `dist` 属性，改为 `@Mod(ServerStasis.MODID)` + `ModContainer` 构造器注入
2. `gradle.properties` 删除硬编码的 `org.gradle.java.home`（原为 Java 17 路径）
3. `build.gradle` 删除重复的 Java 17 toolchain 块，只保留 Java 21
4. `neoforge.mods.toml` 的 `logoFile` 改为 `serverstasis/logo.png`，与实际文件位置一致
5. `playerJoined()` 增加 `isEnabled()` 检查
6. `reconcile()` 调整顺序：先处理玩家在线，再处理重试等待
7. `finishFreeze()` 增加 `frozenSince == 0` 保护
8. `recordFailure()` 不再覆盖 `AUTO_FROZEN` 状态
9. 冻结前保存失败降级为警告，不再阻断冻结

### 新增文件

- `src/main/java/com/hro/serverstasis/ServerStasis.java`
- `src/main/java/com/hro/serverstasis/StasisController.java`
- `src/main/java/com/hro/serverstasis/StasisConfig.java`
- `src/main/templates/META-INF/neoforge.mods.toml`
- `build.gradle` / `gradle.properties` / `settings.gradle`
- `README.md` / `CHANGELOG.md` / `TEST_PLAN.md`

---

## 2026-12-23 · 阶段 2：第二轮代码审查

**状态：已完成，问题已记录**

审查重点：NeoForge API 兼容性、状态机缺陷、异常恢复、边界条件。

发现 4 项阻断级问题（`@Mod` 注解 `dist` 属性不存在、`gradle.properties` 硬编码 Java 17 路径、`build.gradle` 重复 toolchain、`logoFile` 路径不匹配），
3 项状态机缺陷，3 项异常恢复问题，4 项边界条件问题。全部已在阶段 3 合入修正。

---

## 2026-12-23 · 阶段 1：第一轮设计

**状态：已完成**

基于 Server Stasis 1.0.0 设计 1.1.0「Stability Edition」：
无人时自动冻结世界（`tick freeze`），玩家进入时自动恢复，带空服倒计时、重试退避、运行时开关与 `/stasis` 命令。

---

## 待办

- [ ] 本地 JDK 21 执行 `./gradlew build` 验证编译
- [ ] 测试服实测 `ServerTickEvent.Post` 在冻结状态下是否触发（P0）
- [ ] 实测玩家进入自动恢复链路
- [ ] 实测外部 `/tick unfreeze` 后的状态清理
- [ ] 实测配置热重载：删除/损坏 toml 后服务器不崩
- [ ] 实测 `startupGraceSeconds` / `respectManualFreeze` / `stateCheckIntervalSeconds` / `debug` 生效
- [ ] 实测 `respectManualFreeze=false` 解除外部冻结后不会立即重新冻结
- [ ] 实测 `enabled=false` 时玩家仍能进入已冻结的世界
- [x] 第六轮审查及 P1/P2 修正合入
- [ ] 实测 T14～T19（见 TEST_PLAN.md）
