# Server Stasis 1.2.0 测试计划

> 说明：本文件用于持续跟进测试进度。每完成一项请把 `[ ]` 改成 `[x]`，
> 并在「实测记录」里补上日期、现象与结论。需要我协助时直接说一声。

---

## 1.2.0 验证快照（2026-12-24）

### 已实际执行的检查

| 检查 | 命令/范围 | 结果 |
|---|---|---|
| 控制器单元测试 | `gradlew.bat test`；JUnit Jupiter 5.11.4；伪时钟/伪主机 | **23 / 23 PASSED** |
| 无缓存清洁构建 | `gradlew.bat clean build --no-build-cache --rerun-tasks --console=plain`；Windows 11、Microsoft JDK 21.0.13.1、Gradle 8.14.3、NeoForge 21.1.268 | **BUILD SUCCESSFUL** |
| 产物门禁 | `verifyJar`（由 `check`/`build` 自动触发） | **通过**：展开后的 `version="1.2.0"`、`environment="SERVER"`、主类/端口/设置/配置类、logo、语言文件齐全 |
| 产物校验和 | Python `zipfile` 独立打开并逐项检查；`sha256sum -c` 兼容格式 | **通过**：1,582,670 字节；SHA-256 `4a87e402966788b183931b834217bfdd4a28ec284ed61d573cf51696b86b3329` |
| 可重现性 | 再次 `clean verifyJar --no-build-cache`，对比两次主 Jar 哈希 | **通过**：两次哈希完全一致 |
| 真实专用服务端冒烟 | `gradlew.bat runServer` 启动 NeoForge 21.1.268 Dedicated Server（JDK 21，隔离开发世界，本机 RCON）；无客户端登录 | **通过**：模组加载初始化、空服自动冻结、冻结后每 5 秒继续评估、命令、时长累计、外部冻结/解冻、有效热重载、优雅停服；无 ERROR/FATAL |
| CI 工作流 YAML | PyYAML 解析；人工核对事件、矩阵、权限、条件 | **语法通过**；远端 Actions 运行需推送后验证 |

> 构建环境中的网络绕行（本机 Gradle init 脚本重定向 NeoForged 官方 CDN 镜像、本机代理端口）仅用于本机，不写入仓库。真实服务端冒烟为真实 JVM/NeoForge/世界，但没有真实客户端加入，也不等同于生产服全量回归。

### 真实专用服务端冒烟记录（2026-12-24）

- 启动方式：在 `ServerStasis-1.2.0` 执行 `gradlew.bat runServer --console=plain`（JDK 21，真实 NeoForge `21.1.268` / Minecraft `1.21.1`）。隔离开发世界位于被 `.gitignore` 忽略的 `run/`；临时 RCON 仅监听本机 `25576`，不写入仓库，测试结束已优雅停服且无残留进程/监听。
- 启动配置：`startupGraceSeconds=8`、`emptyDelaySeconds=8`、`stateCheckIntervalSeconds=5`、`debug=true`、`respectManualFreeze=true`，其余默认。
- 证据日志（未提交，保留于本机工作副本）：`work/v120-runserver-evidence.log`（第一次完整 RCON 流程）、`work/v120-runtime-evidence-run3.log`（自有冻结外部解冻与热重载）。关键输出摘录如下：

| 时间 | 操作/现象 | 结果与判定 |
|---|---|---|
| 18:17:12 | 模组加载 | `Server Stasis 1.2.0 initialized.`；NeoForge `21.1.268`，无链接/方法缺失错误 |
| 18:17:18.637 | `Controller started.` | 进入真实服务端事件链 |
| 18:17:23、18:17:28 | 启动保护期内检查 | `state=ACTIVE, frozen=false`；8 秒内未倒计时/冻结 |
| 18:17:28.689 | 保护期结束且空服 | `Server empty, freezing in 8 seconds.` |
| 18:17:38.814 | 倒计时满 8 秒并保存 | `World frozen. Total freezes=1.`；随后 RCON status：`state=AUTO_FROZEN, frozen=true, ownsFreeze=true, freezes=1`，`currentFrozenSeconds` 2→4、`totalFrozenSeconds` 2→4 |
| 18:17:43.789 / 48.790 / 53.838 / 58.889 | **冻结期间**继续输出调试评估日志 | 均 `state=AUTO_FROZEN, frozen=true, ownsFreeze=true` → **T1 P0 通过，Post 事件仍触发** |
| 18:17:59 | RCON `stasis resume` | `World resumed.`；`World resumed after 20 seconds.`；状态 `ACTIVE, frozen=false, ownsFreeze=false, freezes=1, currentFrozenSeconds=0, totalFrozenSeconds=20` |
| 18:17:59 → 18:18:10 | 管理员 `tick freeze` | RCON status 两次均为 `EXTERNAL_FROZEN, frozen=true, ownsFreeze=false, freezes=1, currentFrozenSeconds=0, totalFrozenSeconds=20`；外部冻结的 5+ 秒未计入 → **T17 通过** |
| 18:18:14 → 18:18:20 | 管理员 `tick unfreeze` | 下一周期状态 `COUNTDOWN, frozen=false, ownsFreeze=false, freezes=1, currentFrozenSeconds=0, totalFrozenSeconds=20`；外部冻结解除后重新评估 |
| 18:18:20 → 18:18:41 | `stasis disable` 等待 6 秒，再 `stasis enable` 等待 | `Disabled.` 后两次 status 均 `DISABLED, enabled=false, frozen=false, freezes=1`；`Enabled.` 后 `ACTIVE` → `COUNTDOWN` → `18:18:39.194 World frozen. Total freezes=2.`；18:18:46 status `AUTO_FROZEN, currentFrozenSeconds=6, totalFrozenSeconds=27, freezes=2` → **T15 命令禁用分支与重新计时实机通过** |
| 18:18:46 | 再次 `stasis resume` | `World resumed after 6 seconds.`；status `ACTIVE, ownsFreeze=false, currentFrozenSeconds=0, totalFrozenSeconds=27` |
| 18:18:48 | RCON `stop` | 控制器 `Stopping. Freezes=2, failures=0.`；Minecraft `Stopping server`、保存全部维度并正常退出；进程/端口消失 → **T11 通过** |
| 18:20:39 → 18:20:48（第二次 RCON 运行） | 自由冻结 30 秒后管理员 `tick unfreeze` | 日志 `External unfreeze detected, clearing ownership.`；status `COUNTDOWN, frozen=false, ownsFreeze=false, currentFrozenSeconds=0, totalFrozenSeconds=30, freezes=1` → **T4 通过（自有冻结 + 外部解冻）** |
| 18:21:13 → 18:22:02（同一运行） | 有效热改 `respectManualFreeze=false`（当时存在管理员外部冻结） | 文件被加载，状态自动由 `EXTERNAL_FROZEN` 回到 `ACTIVE, frozen=false, ownsFreeze=false`；随后进入 `COUNTDOWN` 并输出 `freezing in 60 seconds`，未立即重新冻结 → **T4b/T6 有效热重载通过** |
| 18:22:07 | 第二次 RCON `stop` | `Stopping. Freezes=1, failures=0.`，正常保存退出；全程无 `[Server thread/ERROR|FATAL]`、无 tick 循环异常或崩溃报告 |

> 说明：开发过程中两次通过终端 Ctrl+C 强行中断的实例不计入验收；以 RCON `stop` 的两次完整运行与保存日志为准。临时 RCON 密码仅用于本机回环测试且位于忽略目录，提交与最终交付不包含运行目录。

### 自动化覆盖映射

以下映射全部位于 `src/test/java/com/hro/serverstasis/StasisControllerTest.java`；它们驱动与生产环境相同的 `StasisController`，但用伪主机代替 Minecraft 服务端。

| 计划项 | 自动化覆盖 | 状态 |
|---|---|---|
| T7 `emptyDelaySeconds=0` | `zeroDelayAndZeroGraceFreezeOnFirstEvaluationWithoutSavingWhenDisabled` | 自动化通过 |
| T8 `startupGraceSeconds=0`、保护期边界 | `zeroDelayAndZeroGraceFreezeOnFirstEvaluationWithoutSavingWhenDisabled`、`gracePeriodThenCountdownThenFreeze` | 自动化通过 |
| T9 冻结前保存失败/异常 | `saveFailureReportedByServerStillFreezes`、`saveExceptionStillFreezes`（伪主机抛异常/返回 false） | 控制器路径自动化通过；真实存档 I/O 未测 |
| T10 玩家快速进出 | `recentJoinAndLeaveDoNotCauseAnInstantFreezeAtZeroDelay`、`recentLeaveIsGuardedSeparatelyFromOlderJoinActivity` | 控制器路径自动化通过；真实事件顺序未测 |
| T11 停止清理、停止异常清理 | `commandsAndTicksAreSafeBeforeStartAndAfterStop`、`stoppingCleansUpEvenIfReleasingTheFreezeThrows`、`disableDoesNotReleaseAnExternalFreeze` | 自动化通过 |
| T12 清洁构建与产物 | 本地真实 `clean build --no-build-cache --rerun-tasks` | **通过**（见上表） |
| T14 冻结行为矩阵 | `respectManualFreezeKeepsForeignFreezeAndExcludesItFromStatistics`、`respectManualFreezeFalseReleasesForeignFreezeAndStartsAFreshCountdown`、`respectManualFreezeFalseAlsoReleasesForeignFreezeWhilePlayersAreOnline`、`playerJoinReleasesOwnedFreezeAndPausedTimeIsCountedExactlyOnce`、`disableDoesNotReleaseAnExternalFreeze` | 核心策略/空服与有人分支自动化通过；真实 `/tick` 与客户端未测 |
| T15 禁用再启用、重复启用 | `disableAndEnableStartACompleteNewCountdown`、`repeatedEnableDoesNotResetARunningCountdown`、`playerJoinStillReleasesOurFreezeAfterConfigIsDisabled` | 自动化通过 |
| T16 冻结中修改启动保护期 | `increasingStartupGraceWhileFrozenDoesNotDiscardOwnership` | 自动化通过 |
| T17 外部冻结状态显示 | `respectManualFreezeKeepsForeignFreezeAndExcludesItFromStatistics`、`disableDoesNotReleaseAnExternalFreeze` | 自动化通过 |
| T18 配置异常、未运行保护、停止异常 | `firstConfigReadFailureUsesSafeDisabledModeUntilRecovery`、`failedReloadKeepsTheWholeLastGoodSnapshot`、`enableExplainsWhyItDidNothing`、`commandsAndTicksAreSafeBeforeStartAndAfterStop`、`stoppingCleansUpEvenIfReleasingTheFreezeThrows` | 自动化通过（状态机路径） |
| T19 冻结时长统计 | `playerJoinReleasesOwnedFreezeAndPausedTimeIsCountedExactlyOnce`、`externalUnfreezeClearsOwnershipButKeepsCompletedFrozenTime` | 自动化通过 |
| 其他回归 | `checkIntervalIsHonoured`、`zeroDelay...`、`freezeFailureEntersRetryWaitThenRecoversAfterBackoff`、`gracePeriodThenCountdownThenFreeze` | 检查周期、零延迟、失败退避、保护期自动化通过 |

### 仍需实机执行

已完成的无玩家专用服务端冒烟覆盖：T1、T3（8 秒替代 30 秒同逻辑）、T4、T4b、T5、T6（启动时 delay/grace/interval/debug 及有效热改 respectManualFreeze、重载后 delay=60）、T11、T12、T17、T19 的状态机部分；T4c 仅完成自动化，不包含真实客户端登录。

仍待：**T2、T4c**（真实客户端登录与恢复）、**T6b** 损坏 TOML 启动/删除重建后半、**T9** 真实存档故障/磁盘只读、**T10** 真实玩家事件、**T13** 与 200+ 模组共存、**T14** 完整矩阵的客户端侧、**T16** 真实冻结中热改启动保护期（已有伪时钟自动化）。这些项目完成前，1.2.0 的结论为“构建、状态机单测与无玩家专用服务端冒烟通过”，不是“全部生产场景验证完毕”。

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
- **状态**：`[x]` **实机通过（2026-12-24）**：隔离 NeoForge 21.1.268 专用服务端，`World frozen. Total freezes=1.` 后仍每 5 秒评估，连续多次 `state=AUTO_FROZEN, frozen=true`。见上方冒烟记录。

### T2. 玩家进入后自动恢复

- **目的**：确认 `PlayerLoggedInEvent` 能解除冻结。
- **步骤**：
  1. 让服务器进入冻结状态（T1 通过后）。
  2. 用客户端登录。
  3. 观察日志是否出现 `[ServerStasis] World resumed after ... seconds.`。
  4. 进服后确认世界时间、实体、机器是否正常运转。
- **判定**：玩家能正常进入且世界恢复运转 → 通过。
- **状态**：`[ ]` **真实客户端未测**。控制器 `playerJoined()` 解除自有冻结已由 `playerJoinReleasesOwnedFreezeAndPausedTimeIsCountedExactlyOnce`、`playerJoinStillReleasesOurFreezeAfterConfigIsDisabled` 覆盖；本次仅做无客户端专用服务端冒烟，未验证真实玩家进入。

---

## P1 · 功能验证

### T3. 空服倒计时与冻结

- **步骤**：`emptyDelaySeconds=30`，开服后不登录，观察 30 秒后是否冻结。
- **状态**：`[x]` **实机通过（2026-12-24，delay=8 秒）**：真实世界经历启动保护期→空服倒计时→冻结并保存三个维度；同逻辑，测试用 8 秒缩短等待。

### T4. 外部 `/tick unfreeze` 后的状态清理

- **步骤**：冻结后手动执行 `/tick unfreeze`，观察日志是否出现 `External unfreeze detected`，`/stasis status` 的 `ownsFreeze` 是否变为 `false`。
- **状态**：`[x]` **实机通过（2026-12-24）**：自有冻结 30 秒后由管理员 `tick unfreeze`，日志出现 `External unfreeze detected, clearing ownership.`；`state=COUNTDOWN, frozen=false, ownsFreeze=false, totalFrozenSeconds=30`。

### T4b. `respectManualFreeze=false` 接管外部冻结

- **步骤**：
  1. 把 `respectManualFreeze` 设为 `false`，重启。
  2. 手动执行 `/tick freeze`。
  3. 等待一个 `stateCheckIntervalSeconds` 周期，观察日志与 `/stasis status`。
  4. 再等待一个 `emptyDelaySeconds` 周期，确认不会立即重新冻结。
- **预期**：模组解除外部冻结，`emptySince` 重置，倒计时重新开始。
- **状态**：`[x]` **实机通过（2026-12-24，有效热重载路径）**：管理员外部冻结存在时热改 `respectManualFreeze=false`，控制器自动解除外部冻结，随后 `COUNTDOWN` 并重新完整输出 `freezing in 60 seconds`；`true` 分支实机保持 `EXTERNAL_FROZEN`、`false` 分支控制器单测同时覆盖。

### T4c. `enabled=false` 时玩家进入已冻结的世界

- **步骤**：
  1. 让服务器进入模组冻结状态。
  2. 运行中热加载 `enabled=false`（不要重启，否则会丢失冻结所有权）。
  3. 在下一次周期检查之前用客户端登录。
- **预期**：玩家能正常进入，世界解冻。若登录发生在周期检查之后，则只验证了周期解冻，不算通过。
- **状态**：`[ ]` **真实客户端未测**。`playerJoinStillReleasesOurFreezeAfterConfigIsDisabled` 自动化验证：配置禁用后 `playerJoined()` 先释放自有冻结，玩家可进入；仍需真实登录事件时序回归。

### T5. `/stasis` 命令

- **步骤**：分别执行 `/stasis status`、`/stasis disable`、`/stasis enable`、`/stasis resume`，确认返回信息与状态变化符合预期。
- **状态**：`[x]` **实机通过（2026-12-24）**：RCON 以 OP 身份执行四个命令；返回 `World resumed.`、`Disabled.`、`Enabled.` 与 status 字段符合预期，禁用期间不冻结，启用后重新倒计时，resume 释放自有冻结并保留累计时长。

### T6. 配置项生效

- **步骤**：修改 `serverstasis-common.toml` 的 `emptyDelaySeconds`、`saveBeforeFreeze`、`respectManualFreeze`、`startupGraceSeconds`、`stateCheckIntervalSeconds`、`debug`，重启后确认行为随之变化。
- **状态**：`[ ]` **部分实机通过**：已观察启动配置 `emptyDelaySeconds=8`、`startupGraceSeconds=8`、`stateCheckIntervalSeconds=5`、`debug=true`、`saveBeforeFreeze=true`（日志实际保存）+ `respectManualFreeze` 有效；`saveBeforeFreeze=false`、自定义 `retryDelaySeconds` 的真实端口未逐项实机测试（保存开关/退避有伪主机自动化）。

### T6b. 配置热重载 / 配置损坏

- **步骤**：
  1. 运行中修改有效配置，等待一个检查周期，确认新值生效。
  2. 把 `serverstasis-common.toml` 改成非法 toml（如删掉一个引号），重启服务器，记录 NeoForge 加载阶段的表现。
  3. 删除该 toml 后重启，观察是否自动重建默认配置。
- **预期**：控制器读取异常时保留上次有效快照；加载器解析失败不属于控制器保护范围，单独记录。
- **状态**：`[ ]` **部分实机通过**：运行中修改有效配置（`respectManualFreeze=false` 并随文件重载）已被控制器读取并生效；非法 TOML 重启与删除 TOML 后自动重建尚未实测。控制器读取异常、保留整组旧快照与恢复已由 `firstConfigReadFailureUsesSafeDisabledModeUntilRecovery`、`failedReloadKeepsTheWholeLastGoodSnapshot` 自动化覆盖。

---

## P2 · 边界与异常

### T7. `emptyDelaySeconds=0`

- **预期**：立即冻结，不输出倒计时日志。
- **状态**：`[x]` **自动化通过（伪时钟）**：`zeroDelayAndZeroGraceFreezeOnFirstEvaluationWithoutSavingWhenDisabled`；真实服务端未单独用 0 秒值实跑，但非零倒计时/冻结链路已实机验证。

### T8. `startupGraceSeconds=0`

- **预期**：开服后立即进入冻结判定（注意世界可能尚未加载完）。
- **状态**：`[x]` **自动化通过（伪时钟）**：零保护期首轮评估冻结；真实服务端已观察非零保护期行为与到期后的倒计时，未实测 0 秒值。

### T9. 冻结前保存失败

- **步骤**：模拟保存失败（如临时把存档目录设为只读），观察是否仍继续冻结并输出警告。
- **状态**：`[ ]` **真实存档 I/O 未测**。伪主机返回 false / 抛异常时仍继续冻结已由 `saveFailureReportedByServerStillFreezes`、`saveExceptionStillFreezes` 覆盖；真实服务端已验证正常保存成功路径。

### T10. 玩家快速进出

- **步骤**：玩家登录后立刻退出，反复多次，观察是否出现冻结/解冻抖动或 `ownsFreeze` 残留。
- **状态**：`[ ]` **真实玩家事件未测**。快速进出宽限与 `lastLeaveTime` 独立守卫已由 `recentJoinAndLeaveDoNotCauseAnInstantFreezeAtZeroDelay`、`recentLeaveIsGuardedSeparatelyFromOlderJoinActivity` 自动化覆盖。

### T11. 服务器关闭时的清理

- **步骤**：冻结状态下执行 `/stop`，观察日志是否正常输出 `Stopping. Freezes=..., failures=...`，且无异常堆栈。
- **状态**：`[x]` **实机通过（2026-12-24）**：两次 RCON `stop` 优雅退出分别输出 `Stopping. Freezes=2, failures=0.` 与 `Stopping. Freezes=1, failures=0.`；世界保存、进程退出，无 ERROR/FATAL 或异常堆栈。异常路径清理另有伪主机单测。

---

## P3 · 构建与兼容

### T12. 本地编译

- **步骤**：JDK 21 环境执行 `./gradlew build`。
- **预期**：编译通过，`build/libs/` 生成 jar。
- **状态**：`[x]` **1.2.0 已通过（2026-12-24）**：JDK 21 + Gradle 8.14.3 + NeoForge 21.1.268，`clean build --no-build-cache --rerun-tasks` 成功，23 个单元测试通过，`verifyJar` 通过，主 Jar 1,582,670 字节，SHA-256 见上方验证快照。

### T13. 与现有模组共存

- **步骤**：把 jar 放进本服 `/mods`（当前约 200+ 模组），启动后确认无模组冲突、无 `Missing or unsupported` 报错。
- **状态**：`[ ]` 未测

---

## 第六轮回归（自动化/无玩家冒烟进度见顶部；真实客户端与多人服仍待测）

### T14. 冻结行为矩阵（P1）

- **步骤**：启用模组，分别在 `respectManualFreeze=true/false` 下验证四种情形：自有冻结+空服、自有冻结+有人、外部冻结+空服、外部冻结+有人。
- **预期**：自有冻结空服保持、有人解除；外部冻结在 true 时保留并显示 `EXTERNAL_FROZEN`，false 时解除并重新计时。外部冻结不计入本模组冻结时长。
- **状态**：`[ ]` **部分完成**：真实无玩家服务端已验证自有冻结空服保持、外部冻结 true 保留/不计时、管理员解冻后清理、热改 false 接管；玩家在线/玩家登录侧（含自有冻结+有人、外部冻结+有人）仅由单元测试伪主机覆盖，真实客户端矩阵未测。

### T15. 禁用再启用后的倒计时重置（P1）

- **步骤**：倒计时进行中禁用，等待超过原 `emptyDelaySeconds` 后重新启用；命令禁用与配置禁用分别测试。
- **预期**：从新评估开始完整计时；配置禁用时 `enable` 说明原因；重复开启不重置倒计时。
- **状态**：`[x]` **自动化通过 + 命令禁用分支实机通过（2026-12-24）**：真实 `/stasis disable` 后等待 6 秒保持禁用，`enable` 后重新完整计时并第二次冻结；配置禁用、`enable()` 原因文本、重复启用不重置由 `disableAndEnableStartACompleteNewCountdown`、`repeatedEnableDoesNotResetARunningCountdown`、`enableExplainsWhyItDidNothing` 覆盖。

### T16. 冻结期间修改启动保护期（P1）

- **步骤**：自有冻结期间热改 `startupGraceSeconds` 至超过当前运行时间。
- **预期**：仍为 `AUTO_FROZEN`，玩家登录可恢复，保护期内不发起新冻结。
- **状态**：`[x]` **自动化通过（伪时钟）**：`increasingStartupGraceWhileFrozenDoesNotDiscardOwnership` 验证仍为 `AUTO_FROZEN`、自有冻结未丢失、伪玩家登录后解除；真实服务端热改此值的玩家登录侧未单独实跑。

### T17. 外部冻结状态显示（P1）

- **步骤**：手动 `/tick freeze`，`respectManualFreeze=true`，等待一个检查周期。
- **预期**：`state=EXTERNAL_FROZEN`、`ownsFreeze=false`；手动解除后重新评估。
- **状态**：`[x]` **实机通过（2026-12-24）**：RCON `tick freeze` 后 `state=EXTERNAL_FROZEN, frozen=true, ownsFreeze=false, freezes=1`，`currentFrozenSeconds` 保持 0、累计保持 20；`tick unfreeze` 后重新进入倒计时。

### T18. 配置读取异常（P2）

- **步骤**：在测试桩中模拟配置读取抛异常：首次失败、已有快照后失败、恢复后。
- **预期**：首次失败不主动冻结；已有快照后任一字段失败保留整组旧值；恢复后 `configUnavailable=false`。同时验证未运行时命令提示、停止异常后引用与时间戳清理。
- **状态**：`[x]` **自动化通过（伪配置源异常注入）**：`firstConfigReadFailureUsesSafeDisabledModeUntilRecovery`、`failedReloadKeepsTheWholeLastGoodSnapshot`、`enableExplainsWhyItDidNothing`、`commandsAndTicksAreSafeBeforeStartAndAfterStop`、`stoppingCleansUpEvenIfReleasingTheFreezeThrows`。

### T19. 冻结时长统计（P2）

- **步骤**：自有冻结中两次查询间隔至少 5 秒；恢复后再次冻结并查询。
- **预期**：`currentFrozenSeconds` 与 `totalFrozenSeconds` 递增；恢复后当前清零、累计不重复；第二次冻结继续累计；旧字段 `frozenSeconds` 与累计一致。
- **状态**：`[x]` **实机通过（2026-12-24）**：RCON status 实测 `current/total` 2→4、恢复后 `current=0,total=20`、第二次冻结后 6/27（第二段贡献保留）、再次恢复后 `current=0,total=27`，旧字段 `frozenSeconds` 始终等于累计；另有伪时钟精确累计单测。

---

## 实测记录

| 日期 | 项目 | 现象 | 结论 |
|---|---|---|---|
| — | — | 尚未开始实测 | — |
| 2026-12-24 | 1.2.0 T12 / 单元测试 / verifyJar / 可重现性 | JDK 21 + Gradle 8.14.3 + NeoForge 21.1.268 清洁构建成功；23/23 单测通过；主 Jar/源码 Jar/校验和生成；两次清洁构建哈希一致 | 构建与状态机自动化通过 |
| 2026-12-24 | 1.2.0 专用服务端无玩家冒烟（T1/T3/T4/T4b/T5/T11/T15/T17/T19 等） | 真实加载 NeoForge 21.1.268；空服自动冻结、冻结后继续评估；RCON 实测命令、外部冻结、时长累计、热重载接管、优雅停服，无 tick 异常 | 构建、控制面与无玩家实机链路通过；真实客户端/存档故障/模组共存仍待测 |
