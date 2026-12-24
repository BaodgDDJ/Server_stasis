# Server Stasis 1.1.0 测试计划

> 说明：本文件用于持续跟进测试进度。每完成一项请把 `[ ]` 改成 `[x]`，
> 并在「实测记录」里补上日期、现象与结论。需要我协助时直接说一声。

---

## V1.1.0 维护验证快照（2026-12-24，`release/1.1.0`）

### 已实际执行的检查

| 检查 | 范围/环境 | 结果 |
|---|---|---|
| 单元测试 | JUnit Jupiter 5.11.4；伪时钟/伪主机/伪配置源；`StasisControllerTest` | **23 / 23 PASSED**，0 skipped/failed/errors |
| 无缓存清洁构建 | Windows 11，JDK `21.0.13.1`，Gradle Wrapper `8.14.3`，NeoForge `21.1.194`，Minecraft `1.21.1`；`clean build --no-build-cache --rerun-tasks --console=plain` | **BUILD SUCCESSFUL** |
| 产物门禁 | `verifyJar`（由 `check`/`build` 触发）+ Python `zipfile` 独立检查 | **通过**：`serverstasis-1.1.0.jar` 1,582,675 字节；ZIP 完整；元数据 `version="1.1.0"`、`environment="SERVER"`、NeoForge `[21.1.0,)`、Minecraft `[1.21.1]`；类/logo/语言文件齐全；清单 `Implementation-Version: 1.1.0` |
| 校验和 | 主 Jar 与 `.sha256` | **通过**：SHA-256 `41c03a1484ce062f27099e41dc967a84ce68c72e543f24f79a8cdc3479924f1c`（本地 Windows 构建；官方 Release 附件由 CI 构建，以附件校验文件为准） |
| 真实专用服务端冒烟 | `runServer` 启动真实 NeoForge **21.1.194** Dedicated Server，无玩家、仅本机 RCON | **通过**：见下节；无 ERROR/FATAL 或 tick 异常 |
| GitHub Actions | 维护分支 push / PR / 标签工作流 | 以该提交对应 Actions 结果为准；标签发布由版本一致性门禁把关 |

> 本机网络绕行（临时 Gradle init 脚本重定向 NeoForged 官方 CDN 镜像、本机代理端口）不写入仓库；CI 使用标准托管网络。以下结果仅针对 V1.1.0 维护分支及其真实 NeoForge 21.1.194 服务端，不借用 V1.2.0 的实机日志。

### 自动化覆盖映射（同一 `StasisController` 状态机）

- T7/T8 零延迟/零保护期与边界：`zeroDelayAndZeroGraceFreezeOnFirstEvaluationWithoutSavingWhenDisabled`、`gracePeriodThenCountdownThenFreeze`；检查周期：`checkIntervalIsHonoured`。
- T9 保存路径：`saveFailureReportedByServerStillFreezes`、`saveExceptionStillFreezes`（伪主机返回 false/抛异常；真实存档 I/O 未测）。
- T10 快速进出：`recentJoinAndLeaveDoNotCauseAnInstantFreezeAtZeroDelay`、`recentLeaveIsGuardedSeparatelyFromOlderJoinActivity`（伪主机；真实玩家事件未测）。
- T11/T18 停止清理/配置异常/命令边界：`commandsAndTicksAreSafeBeforeStartAndAfterStop`、`stoppingCleansUpEvenIfReleasingTheFreezeThrows`、`firstConfigReadFailureUsesSafeDisabledModeUntilRecovery`、`failedReloadKeepsTheWholeLastGoodSnapshot`、`enableExplainsWhyItDidNothing`、`disableDoesNotReleaseAnExternalFreeze`。
- T14 冻结策略核心：`respectManualFreezeKeepsForeignFreezeAndExcludesItFromStatistics`、`respectManualFreezeFalseReleasesForeignFreezeAndStartsAFreshCountdown`、`respectManualFreezeFalseAlsoReleasesForeignFreezeWhilePlayersAreOnline`、`playerJoinReleasesOwnedFreezeAndPausedTimeIsCountedExactlyOnce`（玩家在线/登录侧仅伪主机自动化）。
- T15 禁用/启用/重复启用：`disableAndEnableStartACompleteNewCountdown`、`repeatedEnableDoesNotResetARunningCountdown`、`playerJoinStillReleasesOurFreezeAfterConfigIsDisabled`。
- T16 冻结中增大保护期：`increasingStartupGraceWhileFrozenDoesNotDiscardOwnership`（伪时钟）。
- T17 外部冻结：`respectManualFreezeKeepsForeignFreezeAndExcludesItFromStatistics`、`disableDoesNotReleaseAnExternalFreeze`（本维护分支实机 RCON 流程未单独复跑外部 `/tick freeze`，只记为自动化通过）。
- T19 冻结时长：`playerJoinReleasesOwnedFreezeAndPausedTimeIsCountedExactlyOnce`、`externalUnfreezeClearsOwnershipButKeepsCompletedFrozenTime`，并有本次实机 RCON 递增证据。
- 其他：`zeroDelay...`、`freezeFailureEntersRetryWaitThenRecoversAfterBackoff` 覆盖零延迟、失败退避。

### 真实专用服务端冒烟记录（本维护分支）

证据日志：本机工作副本 `work/v110-maintenance-runtime-evidence.log`（不提交）。隔离 `run/` 在 `.gitignore` 内，RCON 仅本机回环，测试后优雅退出且无残留进程/端口。

- 配置：`startupGraceSeconds=8`、`emptyDelaySeconds=8`、`stateCheckIntervalSeconds=5`、`debug=true`、`respectManualFreeze=true`，其余默认。
- `19:47:15.363` NeoForge `21.1.194` / MC `1.21.1` 加载；`19:47:15.376` `[ServerStasis] Server Stasis 1.1.0 (maintenance) initialized.`；`19:47:21.740 Controller started.`；`Done (4.518s)`。
- 启动保护期：`19:47:26.744`、`19:47:31.794` 两次 `state=ACTIVE, frozen=false`；保护期满后 `19:47:31.795 Server empty, freezing in 8 seconds.`，`19:47:36.843`/`19:47:41.843` `COUNTDOWN`。
- 自动冻结：`19:47:41.942 World frozen. Total freezes=1.`，真实保存世界完成。随后 RCON status：`19:47:52 state=AUTO_FROZEN, frozen=true, ownsFreeze=true, freezes=1, currentFrozenSeconds=10,totalFrozenSeconds=10`。
- **T1（P0）通过**：冻结后 `19:47:46.892`、`19:47:51.893`、`19:47:56.942` 均输出 `debug: state=AUTO_FROZEN, ... frozen=true, ownsFreeze=true`，间隔约 5 秒，证明 `ServerTickEvent.Post` 仍被调度。
- T19 实机：`19:47:55 current/total=13`；`19:47:57 current/total=15`；`stasis resume` 后 `World resumed.`、`World resumed after 15 seconds.`，status `ACTIVE, frozen=false, ownsFreeze=false, current=0,total=15`，当前清零、累计保留。
- T5 命令实机：`stasis status`、`stasis resume`、`stasis disable`（status `DISABLED, enabled=false, frozen=false, total=15`）、`stasis enable`（status `ACTIVE, enabled=true, total=15`）返回与状态一致。
- T11 实机：RCON `stop` → `Stopping. Freezes=1, failures=0.`；Minecraft `Stopping server`、保存世界、正常退出；日志无 `[Server thread/ERROR|FATAL]`、无 tick 循环异常/崩溃。

### 仍待真实环境回归（不标记通过）

T2/T4c 真实客户端登录与恢复、T4 自有冻结被外部 `/tick unfreeze` 清理及 T4b 的热重载接管（本分支仅自动化）、T6 全量配置实机、T6b 有效热重载/损坏 TOML/删除重建、T9 真实存档 I/O 故障、T10 真实玩家快速进出、T13 与 200+ 模组共存、T14 完整客户端矩阵、T16 真实冻结中热改保护期实机。发布口径是“构建、23 项单测、产物校验与无玩家 NeoForge 21.1.194 专用服务端冒烟通过”，不等同于生产客户端/全量模组验证。

---

## P0 · 阻断级（不通过则整个方案不可用）

### T1. 冻结状态下 `ServerTickEvent.Post` 是否仍触发

- **目的**：确认 `reconcile()` 在 `tick freeze` 期间仍能被驱动。
- **步骤**：
  1. 测试服装好模组，`enabled=true`、`emptyDelaySeconds=10`、`startupGraceSeconds=30`、`stateCheckIntervalSeconds=5`、`debug=true`。
  2. 开服后不登录，等待 50～60 秒（启动保护期 + 空服倒计时 + 检查周期）。
  3. 观察日志是否出现 `[ServerStasis] World frozen.`。
  4. 冻结后继续观察 60 秒，看是否仍有 `reconcile` 相关日志（可临时开 `debug=true`）。
- **判定**：冻结后仍能周期性进入 `reconcile()` → 通过。
- **不通过时的降级方案**：把监听从 `ServerTickEvent.Post` 改为 `ServerTickEvent.Pre`，或改用 `ServerTickEvent` 的其它阶段。
- **状态**：`[x]` **维护版本实机通过（2026-12-24）**：NeoForge 21.1.194 专用服务端，`World frozen. Total freezes=1.` 后仍约每 5 秒输出 `state=AUTO_FROZEN, frozen=true, ownsFreeze=true`。见顶部冒烟记录。

### T2. 玩家进入后自动恢复

- **目的**：确认 `PlayerLoggedInEvent` 能解除冻结。
- **步骤**：
  1. 让服务器进入冻结状态（T1 通过后）。
  2. 用客户端登录。
  3. 观察日志是否出现 `[ServerStasis] World resumed after ... seconds.`。
  4. 进服后确认世界时间、实体、机器是否正常运转。
- **判定**：玩家能正常进入且世界恢复运转 → 通过。
- **状态**：`[ ]` 未测

---

## P1 · 功能验证

### T3. 空服倒计时与冻结

- **步骤**：`emptyDelaySeconds=30`，开服后不登录，观察 30 秒后是否冻结。
- **状态**：`[x]` **维护版本实机通过（2026-12-24，delay=8 秒缩短等待）**：启动保护期→空服倒计时→保存世界→冻结，同逻辑；证据时间戳见顶部。

### T4. 外部 `/tick unfreeze` 后的状态清理

- **步骤**：冻结后手动执行 `/tick unfreeze`，观察日志是否出现 `External unfreeze detected`，`/stasis status` 的 `ownsFreeze` 是否变为 `false`。
- **状态**：`[ ]` 未测

### T4b. `respectManualFreeze=false` 接管外部冻结

- **步骤**：
  1. 把 `respectManualFreeze` 设为 `false`，重启。
  2. 手动执行 `/tick freeze`。
  3. 等待一个 `stateCheckIntervalSeconds` 周期，观察日志与 `/stasis status`。
  4. 再等待一个 `emptyDelaySeconds` 周期，确认不会立即重新冻结。
- **预期**：模组解除外部冻结，`emptySince` 重置，倒计时重新开始。
- **状态**：`[ ]` 未测

### T4c. `enabled=false` 时玩家进入已冻结的世界

- **步骤**：
  1. 让服务器进入模组冻结状态。
  2. 运行中热加载 `enabled=false`（不要重启，否则会丢失冻结所有权）。
  3. 在下一次周期检查之前用客户端登录。
- **预期**：玩家能正常进入，世界解冻。若登录发生在周期检查之后，则只验证了周期解冻，不算通过。
- **状态**：`[ ]` 未测

### T5. `/stasis` 命令

- **步骤**：分别执行 `/stasis status`、`/stasis disable`、`/stasis enable`、`/stasis resume`，确认返回信息与状态变化符合预期。
- **状态**：`[x]` **维护版本实机通过（2026-12-24，RCON）**：四个命令返回/状态正确；resume 解冻并保留累计 15 秒，disable 后 `DISABLED/enabled=false/frozen=false`，enable 后 `ACTIVE/enabled=true`。

### T6. 配置项生效

- **步骤**：修改 `serverstasis-common.toml` 的 `emptyDelaySeconds`、`saveBeforeFreeze`、`respectManualFreeze`、`startupGraceSeconds`、`stateCheckIntervalSeconds`、`debug`，重启后确认行为随之变化。
- **状态**：`[ ]` 未测

### T6b. 配置热重载 / 配置损坏

- **步骤**：
  1. 运行中修改有效配置，等待一个检查周期，确认新值生效。
  2. 把 `serverstasis-common.toml` 改成非法 toml（如删掉一个引号），重启服务器，记录 NeoForge 加载阶段的表现。
  3. 删除该 toml 后重启，观察是否自动重建默认配置。
- **预期**：控制器读取异常时保留上次有效快照；加载器解析失败不属于控制器保护范围，单独记录。
- **状态**：`[ ]` 未测

---

## P2 · 边界与异常

### T7. `emptyDelaySeconds=0`

- **预期**：立即冻结，不输出倒计时日志。
- **状态**：`[ ]` 未测

### T8. `startupGraceSeconds=0`

- **预期**：开服后立即进入冻结判定（注意世界可能尚未加载完）。
- **状态**：`[ ]` 未测

### T9. 冻结前保存失败

- **步骤**：模拟保存失败（如临时把存档目录设为只读），观察是否仍继续冻结并输出警告。
- **状态**：`[ ]` 未测

### T10. 玩家快速进出

- **步骤**：玩家登录后立刻退出，反复多次，观察是否出现冻结/解冻抖动或 `ownsFreeze` 残留。
- **状态**：`[ ]` 未测

### T11. 服务器关闭时的清理

- **步骤**：冻结状态下执行 `/stop`，观察日志是否正常输出 `Stopping. Freezes=..., failures=...`，且无异常堆栈。
- **状态**：`[x]` **维护版本实机通过（2026-12-24）**：RCON `stop` 输出 `Stopping. Freezes=1, failures=0.`，保存/退出正常，无 ERROR/FATAL 或异常堆栈。

---

## P3 · 构建与兼容

### T12. 本地编译

- **步骤**：JDK 21 环境执行 `./gradlew build`。
- **预期**：编译通过，`build/libs/` 生成 jar。
- **状态**：`[x]` **V1.1.0 维护版已通过（2026-12-24）**：JDK 21 + Gradle 8.14.3 + NeoForge 21.1.194，`clean build --no-build-cache --rerun-tasks` 成功，23/23 单测，`verifyJar` 通过，`serverstasis-1.1.0.jar` 1,582,675 字节，本地 SHA-256 见顶部快照。

### T13. 与现有模组共存

- **步骤**：把 jar 放进本服 `/mods`（当前约 200+ 模组），启动后确认无模组冲突、无 `Missing or unsupported` 报错。
- **状态**：`[ ]` 未测

---

## 第六轮回归（均未测，先完成 T12；建议使用隔离测试服）

### T14. 冻结行为矩阵（P1）

- **步骤**：启用模组，分别在 `respectManualFreeze=true/false` 下验证四种情形：自有冻结+空服、自有冻结+有人、外部冻结+空服、外部冻结+有人。
- **预期**：自有冻结空服保持、有人解除；外部冻结在 true 时保留并显示 `EXTERNAL_FROZEN`，false 时解除并重新计时。外部冻结不计入本模组冻结时长。
- **状态**：`[ ]` 未测

### T15. 禁用再启用后的倒计时重置（P1）

- **步骤**：倒计时进行中禁用，等待超过原 `emptyDelaySeconds` 后重新启用；命令禁用与配置禁用分别测试。
- **预期**：从新评估开始完整计时；配置禁用时 `enable` 说明原因；重复开启不重置倒计时。
- **状态**：`[ ]` 未测

### T16. 冻结期间修改启动保护期（P1）

- **步骤**：自有冻结期间热改 `startupGraceSeconds` 至超过当前运行时间。
- **预期**：仍为 `AUTO_FROZEN`，玩家登录可恢复，保护期内不发起新冻结。
- **状态**：`[ ]` 未测

### T17. 外部冻结状态显示（P1）

- **步骤**：手动 `/tick freeze`，`respectManualFreeze=true`，等待一个检查周期。
- **预期**：`state=EXTERNAL_FROZEN`、`ownsFreeze=false`；手动解除后重新评估。
- **状态**：`[ ]` 未测

### T18. 配置读取异常（P2）

- **步骤**：在测试桩中模拟配置读取抛异常：首次失败、已有快照后失败、恢复后。
- **预期**：首次失败不主动冻结；已有快照后任一字段失败保留整组旧值；恢复后 `configUnavailable=false`。同时验证未运行时命令提示、停止异常后引用与时间戳清理。
- **状态**：`[ ]` 未测

### T19. 冻结时长统计（P2）

- **步骤**：自有冻结中两次查询间隔至少 5 秒；恢复后再次冻结并查询。
- **预期**：`currentFrozenSeconds` 与 `totalFrozenSeconds` 递增；恢复后当前清零、累计不重复；第二次冻结继续累计；旧字段 `frozenSeconds` 与累计一致。
- **状态**：`[x]` **维护版本实机通过（2026-12-24）**：`current/total` 10→13→15 递增，resume 后 current=0,total=15；第二次冻结与外部解冻路径由伪时钟单测 `playerJoinReleasesOwnedFreezeAndPausedTimeIsCountedExactlyOnce`、`externalUnfreezeClearsOwnershipButKeepsCompletedFrozenTime` 覆盖。

---

## 实测记录

| 日期 | 项目 | 现象 | 结论 |
|---|---|---|---|
| 2026-12-24 | T12 / 23 项单元测试 / verifyJar | JDK 21 + Gradle 8.14.3 + NeoForge 21.1.194 清洁构建成功；23/23 PASSED；主 Jar 1,582,675 字节，SHA-256 `41c03a14…`；元数据版本 1.1.0/MC[1.21.1] 正确 | 构建、单测、产物校验通过（本地 Windows） |
| 2026-12-24 | T1/T3/T5/T11/T19：无玩家专用服务端冒烟 | NeoForge 21.1.194 加载真实 1.1.0（maintenance）；8 秒保护期+8 秒倒计时后保存并冻结；冻结后仍每 5 秒评估；RCON 命令、时长 10→13→15/累计保留、优雅停服全部符合 | 控制面与无玩家实机链路通过；客户端/真实故障/模组兼容仍待测 |
