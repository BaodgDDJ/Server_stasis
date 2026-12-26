# Server Stasis 更新日志

本文件记录 Server Stasis 的版本进展：GitHub 当前 Latest 为 1.2.2（2026-12-26 正式发布）；下方保留 1.2.1、1.2.0、1.1.0「Stability Edition」及更早的审查与发布历史。
上游基线：Server Stasis 1.0.0（作者 Hrodebert81，MIT 许可）。

---

## 2026-12-26 · 1.2.2：命令确认与保存风险提示（GitHub Latest）

**状态：已于 2026-12-26 00:50:12 UTC 正式发布为 GitHub Latest。** PR #7 双平台 Build 与站点校验成功后合并为 `main` `ec61636`，annotated tag `v1.2.2` 触发标签工作流 Ubuntu/Windows/Release 三 job 成功；官方 Release 附件已独立下载校验，线上六语言主页与文档同步。这是直接承接发布后专项实测发现的修复补丁：不新增配置项、不改变既有默认值，只修正空闲备份“假成功”并让预冻结保存风险更可见。对已发布 v1.2.1 的二进制不做事后替换。

### 修复一：空闲备份只把 Minecraft 确认接受的命令计为成功

- `StasisHost.runConsoleCommand(String)` 由 `void` 改为返回 `boolean`；生产适配器不再仅凭 `performPrefixedCommand` 未抛异常判断。它把 `CommandResultCallback` 通过 `CommandSourceStack.withCallback` 绑定到该次执行，回调 `onResult(success, result)` 的 `success` 决定是否接受。未知/不完整命令、语法错误或被拒绝执行会得到 `false`。
- `StasisController.runIdleBackup`：只有 `true` 才递增 `backups`、更新 `lastBackup`（启动冷却）并记录 `accepted by Minecraft`。`false` 记录明确 WARN（`rejected by Minecraft`，`Total backups unchanged`，`cooldown not started`），不解冻、不增加 failures、不在同一冻结期反复重试；下一次冻结可重新尝试。`RuntimeException` 仍是非致命警告。
- 实测：V1.2.2 + Simple Backups 4.0.30 中配置错误的 `backup start`，日志清楚记录 `rejected by Minecraft`，`/stasis status` 为 `freezes=1, backups=0, failures=0, saveWarnings=0`，无归档；把运行中配置改为真实 `simplebackups backup start` 后，下一次冻结立即被接受并触发 SimpleBackups 完成归档，证明拒绝没有错误消耗 3600 秒冷却。

### 修复二：预冻结保存前探测关键目标，用 saveWarnings 显式告警

- `StasisHost` 新增 `probeSaveTargets()`：返回 `null` 表示基础可写性探测通过，否则返回简短诊断。生产适配器在服务器世界目录创建一个 `.serverstasis-save-probe-*.tmp` 并实际写 1 字节后尽量清理；再用只读别名外的 `FileChannel.open(path, WRITE)` 不截断地探测 `level.dat` 与已存在的 `level.dat_old` 的共享锁/只读权限。探测不改动存档内容；单个探测临时文件清理失败不会阻断冻结。
- `freezeWorld` 在 `saveBeforeFreeze=true` 时先探测：若返回诊断或探测抛异常，立即 WARN 并递增 `saveWarnings`，说明“Save may fail or be incomplete; continuing to freeze. Check disk health, permissions and backups.”；随后仍会尝试正常保存。原 `saveEverything()` 返回 false 或抛 RuntimeException 时保留非阻断行为，同时递增 `saveWarnings`，告警明确“不保证本次保存可作为备份”。
- `/stasis status` 新增 `saveWarnings=<n>`；停止日志也输出。它只统计风险告警次数，不并入 `failures`（冻结/接管状态机仍可正常）；探测通过也**不代表**保存一定完整——它是补足原版 `saveEverything` 对部分 I/O 错误返回 true 的提前可见性，不是事务或备份替代。
- 实测锁定 `world/level.dat`：08:39:15 V1.2.2 在进入原版保存前即输出 `Pre-freeze save readiness warning: level.dat write probe failed (FileSystemException: ...另一个程序正在使用此文件...) ... saveWarnings=1`。随后原版仍报重命名失败/aborting，模组照常冻结；RCON status 为 `AUTO_FROZEN, freezes=1, failures=0, backups=0, saveWarnings=1`，探针临时文件0残留；锁释放后停服写盘退出码0。`Stopping` 日志带 `saveWarnings=1`。

### 验证（2026-12-26 上午）

- 单元测试由31增至 **34**（`StasisControllerTest` 33 + `BuildInfoTest` 1）：新增拒绝命令不计备份且不启动冷却、之后被接受可正常备份；保存目标探测返回问题与探测抛异常时均不阻断冻结/仍尝试保存且 `saveWarnings=1`；原有保存返回 false/抛异常现在也断言 `saveWarnings=1`。首轮 `clean check --no-daemon --offline` 通过；随后连续两轮 `clean build --no-daemon --offline --no-build-cache --rerun-tasks` 均成功，两轮全部34项测试通过，主 Jar 大小1,587,028字节、SHA-256均为 `4ebf66d68572d4ac6fa4e2e78eb2dad96af58471f429b25ee5f96c9b2d5a8020`，源码 Jar 1,579,973字节与校验和同时生成。
- 真实专用服务端（独立 NeoForge 21.1.268 安装，JDK 21，V1.2.2 本机构建 + Simple Backups 4.0.30）：错误命令08:37:56被回调拒绝，status `backups=0/saveWarnings=0`；热改为正确命令后08:38:11第二次冻结被接受，SimpleBackups完成0.060s并生成396,362字节归档，status `freezes=2, backups=1`；第三次冻结08:38:32在冷却内保持 `freezes=3, backups=1`，归档仍仅1份。正确命令归档与恢复能力已由 V1.2.1 同日实测，本轮 V1.2.2 无存储格式变更。
- 本机 Windows 可重现产物：两轮均1,587,028字节，SHA-256 `4ebf66d68572d4ac6fa4e2e78eb2dad96af58471f429b25ee5f96c9b2d5a8020`。官方 Release CI（Ubuntu）主 Jar 为1,587,025字节、SHA-256 `e537209d150694fd26bf171380f120fd092680d0391687abaf104b2af27f5c40`；源码 Jar 1,579,892字节、SHA-256 `2341e7b1fb0ad40473b29025406627ee74410ef4a07497eb4cafa59b30d69785`。官方 `.sha256` 与下载主 Jar 实测一致、API digest 一致；ZIP CRC 无损坏、20条目齐全，`version="1.2.2"` / `SERVER`。逐条目比较本机与官方：仅 `en_us.json` CRLF/LF（233/228字节）不同，其余11文件大小/CRC相同。
- 原始本机日志（未提交）：`work/v122-check-initial.log`、`work/v122-regression-rejected-then-accepted.log`、`work/v122-save-probe-locked.log`、`work/v122-rcon-*.log`、`work/v122-lock-held.txt`。本轮未派生任何新子代理。
- **远端发布验收（2026-12-26）**：PR #7 head `60a1ab4` 的 Build [51872881516](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51872881516) Ubuntu/Windows 成功，Deploy website [51872881426](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51872881426) 校验成功；合并 `ec61636` 的 main Build [51873039631](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51873039631) 与 Deploy website [51873039623](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51873039623) 均成功；annotated tag `37b9fe2d3d0a837b5129f3286b4d7a9b9f56dda7` → `ec61636` 的 [Build 51873211734](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51873211734) 三 job 成功。[Release v1.2.2](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.2) 非 draft/非 prerelease，API `releases/latest` 为 `v1.2.2`；官方3附件（主Jar、源码Jar、`.sha256`）均 uploaded，已独立下载核验（产物见 `work/release-v1.2.2-assets`，未提交）。V1.2.1 成为上一版本保留 Release 供回退。

### 发布后追加验证与仓库加固（2026-12-26 晚；不改变已发布资产）

- **官方 Ubuntu 成品独立回跑通过**：将官方 `serverstasis-1.2.2.jar`（SHA-256 `e537209d…f5c40`）放入全新独立 NeoForge21.1.268 服务端 `mods/`，同时安装 Simple Backups `1.21-4.0.30`。ModDiscoverer 真实发现并加载成品，`Server Stasis 1.2.2 initialized.`；自动冻结后 `Idle backup command 'simplebackups backup start' accepted by Minecraft. Total backups=1; cooldown started.`，SimpleBackups `Backup completed in 0.065s (421.4 KB / 421.4 KB)`，生成431,508字节归档（SHA-256 `9d25f36e5bf8d58f16ff0dc1a294f10ce246480924a0f619e6248f4bfd618716`）。RCON status `AUTO_FROZEN, frozen=true, ownsFreeze=true, freezes=1, failures=0, backups=1, saveWarnings=0`；stop 优雅退出0，端口无残留。官方 V1.2.2 产物不再只有“下载核验”，补上了真实安装运行证据。
- **连续12轮真实备份 soak**：同一官方 Jar 在 `backupOnFreeze=true`、`backupCommand="simplebackups backup start"`、`backupCooldownSeconds=0`、`emptyDelay=3s`、`saveBeforeFreeze=true`、Simple Backups `FULL_BACKUPS`/`backupsToKeep=10` 下，由外部 RCON 每轮触发 `tick unfreeze`，等待真实倒计时、自动冻结、命令回调接受和 SimpleBackups 完成归档，共12轮。最终 status `AUTO_FROZEN, freezes=12, failures=0, backups=12, saveWarnings=0`；SimpleBackups 完成日志12条、无 ERROR/FATAL；磁盘归档先随每次执行增长，达到保留上限后旋转为10份（包含开始前1份、本轮新建12份，最后留10份）。这说明 V1.2.2 在真实重复冻结/解冻、逐次执行备份命令及第三方保留策略下能稳定循环；是约2分钟加速 soak，不冒充数小时/数天长期生产运行，也未使用真实玩家连接。
- **第二款真实备份模组兼容抽查（有限范围）**：Modrinth `advanced-backups` 项目 `Jrmoreqs` 的 `Advanced Backups 3.7.1`（`AdvancedBackups-neoforge-1.21-3.7.1.jar`，NeoForge1.21/1.21.1，BSD-3-Clause；SHA1/SHA512与Modrinth发布一致，SHA-256 `50a3699f…f496be`）。全新独立 NeoForge21.1.268 + 官方 V1.2.2 Jar 成功加载两者；`/help backup` 实测显示该版本命令为 `/backup start`。V1.2.2 配置 `backupCommand="backup start"`、`backupOnFreeze=true`、cooldown3600：首次冻结时 Stasis `backups=0` 未擅自触发；外部解冻后的第二次冻结22:03:36被回调接受并记录 `Total backups=1; cooldown started.`，Advanced Backups随后真实创建 `backups/world/differential/backup_2026-12-26_22-03-36-full.zip`（339,574字节、ZIP CRC正常、13条目含 level.dat/region/entities/data，manifest记录full backup）；第三次冻结22:04:01在冷却内，status `freezes=3, failures=0, backups=1` 且仍仅1份归档；stop退出0、日志无ERROR/FATAL。**边界**：只验证加载、命令触发、首次差分链的full归档与冷却，未做后续增量、自动计划隔离或恢复工具；此模组日志完成提示不如Simple Backups明确，证据以实际归档+manifest为准，`backups` 仍只是回调接受次数。测试环境 `work/standalone-server-abackups-3.7.1-compat`、日志 `work/abackups-3.7.1-*.log`。
- **Windows/Linux 产物哈希统一（后续 main，未来构建生效）**：新增 `.gitattributes` 规则，将 `src/main/java/**/*.java` 与 `src/main/resources/**/*.json` 规范为 LF。发布 tag `v1.2.2` 仍旧不改；在其后的 `main` 上重新检出属性管理的文件后，Windows+JDK21 连续两轮无缓存清洁构建，主 Jar 为 **1,587,025字节 / `e537209d…f5c40`**，源码 Jar 为 **1,579,892字节 / `2341e7b1…69785`**，与官方 Ubuntu 附件逐字节一致；`verifyJar`、34/34测试与 `.sha256` 生成均正常。GitHub PR #9 初始 head `9fb49d9` 的 [Build 51958611535](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51958611535) Ubuntu/Windows 两 job 成功，独立下载两个上传 artifact 验证：两个平台生成的主 Jar（`e537…f5c40`）、源码 Jar（`2341…69785`）、`.sha256` 文件**彼此且与正式 Release v1.2.2 逐字节一致**（上传的外层artifact压缩包因元数据不同而哈希不同，内层交付物相同）。之前本机 Windows 版本（1,587,028/1,579,973字节）只是 Java/JSON 的 CRLF 差，不含运行逻辑差异。此次仅构建仓库卫生，不提升模组版本、不替换 GitHub Release/Pages。

### 边界与兼容

- 配置键、默认值、COMMON 配置格式、`/stasis` 命令、`ACTIVE/COUNTDOWN/AUTO_FROZEN` 等状态枚举不变；旧 `serverstasis-common.toml` 可直接沿用。`/stasis status` 仅追加 `saveWarnings` 字段，既有字段语义保留。
- `backups` 现在表示 Minecraft 命令回调确认接受的次数，仍不是第三方异步备份完成回执；`saveWarnings` 是保存目标探测/保存 API 的风险提示，不保证未告警时磁盘/文件系统在未来不会出错，也不是存档校验器。真实客户端/多玩家、真实磁盘写满或硬件损坏、200+ 模组长期运行仍待实测。
- 升级建议：V1.2.1 用户应升级到 V1.2.2；V1.1.0 维护线与 V1.2.0 旧 Release 仍保留供回退。首次配置备份命令请核对具体模组版本；已实测 Simple Backups 4.0.30 用 `simplebackups backup start`，Advanced Backups 3.7.1 用 `backup start`；后者仅做有限兼容抽查，未验证恢复。

---

## 2026-12-25 · 1.2.1：可选空闲备份与版本单一来源（上一版本）

**状态：已于 2026-12-25 正式发布为 GitHub Latest。** 开源改动经 PR #4（Ubuntu + Windows CI 全绿）合并为 `main` `1faad32`；annotated tag `v1.2.1` → `1faad32` 触发 Release 工作流全部成功（Build ubuntu/windows、Publish tagged release）。本地证据：`clean build` 两次无缓存重建一致、31 / 31 测试、`verifyJar`、真实 NeoForge 21.1.268 Dedicated Server 的空闲备份派发/冷却/优雅停服均通过；随后又独立下载官方 Release 附件核对哈希、元数据与内容。主 README、测试计划、六语言主页与线上 Pages 已同步，第三方异步备份、真实客户端与磁盘故障仍明确留待实测。

### 接管背景：截图中的失败是什么

- 工作区 `ServerStasis-1.2.1` 草稿所处环境的沙箱阻止 Gradle daemon 的本机 IPC/缓存访问，同时隔离用户目录后无法下载发行包；随后尝试离线解析 `neoform-runtime:1.0.37` 又因仓库 URL/缓存键不匹配失败。这是**本机环境/依赖解析问题，不是 Java 编译错误**。
- 换用本机已缓存的 Gradle 8.14.3/NeoForge 依赖与本地镜像 init 脚本后，草稿本身可以编译；但草稿是从旧 1.1 代码分叉，只含 4 个 Java 源文件，缺 logo、语言资源、测试、许可证、CI 与站点，且没有 `verifyJar`；它生成的 Jar 仅 **14,909 字节**，缺 `serverstasis/logo.png` 和 `assets/serverstasis/lang/en_us.json`，不能作为完整发布包。
- 因此没有直接把“能编译的 14.9 KB 空壳”当成交付，而是保留草稿新增意图、把变更移植到已验证的 1.2.0 主线，补齐资源、测试、门禁与实机验证。原始草稿仅备份于本机 `work/backup/ServerStasis-1.2.1-incoming`，不在最终工程中。

### 新增与行为

- `StasisConfig` 新增 COMMON 配置：`backupOnFreeze`（默认 `false`）、`backupCommand`（默认 `save-all`）、`backupCooldownSeconds`（默认 `1800`，范围 `0..86400`）。
- `StasisSettings` 快照新增不可变 `backup` / `backupCommand` / `backupCooldown`；旧 8 参构造器仅用于不涉及备份的测试并默认关闭。`StasisHost` 新增 `runConsoleCommand` 端口，生产适配器通过 `MinecraftServer.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command)` 在服务端线程派发。
- `StasisController.freezeWorld` 在先保存、调用 `setFrozen(true)`、设置 `AUTO_FROZEN` 并记录成功冻结后调用 `runIdleBackup(now)`。开关关闭、命令 null/空白、仍在冷却内均直接跳过；成功才更新 `lastBackup`、递增 `backupCount` 并记录日志；`RuntimeException` 只记警告，保留冻结与所有权，不增加 `failures`、不启动 retry，也不在持续冻结期间循环重试。
- `/stasis status` 新增 `backups=<n>`；`Stopping` 日志附 `backups`；保留原有全部字段与兼容别名 `frozenSeconds`。草稿中意外移除该兼容字段的部分没有带入。
- `generateBuildInfo` 根据 `mod_version` 生成 `BuildInfo.VERSION`；`ServerStasis` 初始化日志改用 `BuildInfo.VERSION`；`verifyJar` 要求 `BuildInfo.class`；`BuildInfoTest` 对照 Gradle 注入的期望版本，确保 1.2.1 的元数据、运行日志、文件名和测试同步。
- 活动宽限/离开 1 秒保护窗尚未开始计时的分支改为 `resetCountdown(); state = State.ACTIVE;`，不再提前报告 `COUNTDOWN`；原有测试相应更新为断言 `ACTIVE`。

### 验证记录（2026-12-25）

- 集成后首轮 `clean check --offline --no-daemon`：`StasisControllerTest` **30 / 30**、`BuildInfoTest` **1 / 1**，`verifyJar` 通过，无编译警告/错误。随后连续两次 `clean build --no-cache --rerun-tasks --offline --no-daemon` 均 `BUILD SUCCESSFUL`，再次运行全部 31 项测试并产出主 Jar、源码 Jar 与校验和；两次主 Jar 大小/哈希完全一致。
- 本机 Windows 主 Jar：**1,584,735 字节**，SHA-256 `4143a5e3ba425067112dfb723302d3be3ce83e0959b008195b5aed0ccac7c781`；包含 `BuildInfo.class`、模组元数据 `version="1.2.1"`、`environment="SERVER"`、logo 与 `en_us.json`，独立 `zipfile.testzip()` 返回无损坏。
- 真实专用服务端（`gradlew runServer`，NeoForge 21.1.268 / Minecraft 1.21.1，JDK 21，无客户端）：16:44:02 模组日志 `Server Stasis 1.2.1 initialized.`；16:44:10 Dedicated Server Done 且 RCON 就绪；16:44:20 保存后 `World frozen. Total freezes=1.`，紧接着真实服务端输出 `[Server] [IdleBackup] marker-fired-after-freeze` 并记录 `Total backups=1`；16:44:44 `/stasis status` 返回 `AUTO_FROZEN, frozen=true, ownsFreeze=true, freezes=1, failures=0, backups=1, currentFrozenSeconds=23, totalFrozenSeconds=23, frozenSeconds=23`。
- 同一运行：RCON `tick unfreeze` 后控制器记录 `External unfreeze detected, clearing ownership.`；重新倒计时，16:44:50 `World frozen. Total freezes=2.`，因仍在首次备份的时刻起算的 3600 秒冷却内，`lastBackup` 未更新、备份未再次派发；16:44:56 status 为 `AUTO_FROZEN, freezes=2, failures=0, backups=1, currentFrozenSeconds=5, totalFrozenSeconds=30`。RCON `stop` 后记录 `World resumed after 5 seconds.`、`Stopping. Freezes=2, failures=0, backups=1.`，正常保存全部维度并退出，Gradle `BUILD SUCCESSFUL`，端口无残留。
- 原始本机日志（未提交）：`work/v121-repro-build1.log`、`work/v121-repro-build2.log`、`work/v121-runserver.log`、`work/v121-rcon-evidence.log`、`work/v121-integrated-check.log`；构建与 smoke 进程均已结束。
- **远端发布与官方产物（2026-12-25）**：分支 `release/v1.2.1` 提交 `80e5c0a` 推送并创建 GitHub PR #4（附 dsh 徽章），PR Build [51770184803](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770184803) Ubuntu/Windows 成功；合并提交 `1faad32` 的 main Build [51770493237](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770493237) 成功；annotated tag 对象 `ce9a6cfa41d29d75aaeeb479bcfce8934dcc1330` 的 [Build 51770721164](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770721164) Ubuntu/Windows/Release 三 job 成功。[Release v1.2.1](https://github.com/BaodgDDJ/Server_stasis/releases/tag/v1.2.1) 于 10:30:50 UTC 发布，非 draft/非 prerelease，API `releases/latest` 返回 `v1.2.1`。
- **官方 Release 附件**（独立下载至 `work/release-v1.2.1-assets` 校验）：`serverstasis-1.2.1.jar` **1,584,732 字节**、SHA-256 `56b481b7560b587800a8a737f9bad4f61e50434d8bb3886e0c1bf56be6e55b5a`；`serverstasis-1.2.1-sources.jar` 1,578,474 字节、SHA-256 `d1f20d34ab0c8e0eeab95ab2801c6bc6027726e688022c0075a566121c4e5d76`；`.sha256` 内容与官方主 Jar 实测一致，GitHub API 上传 digest 一致，ZIP `testzip()` 无损坏。
- **跨 OS 哈希差异定位**：官方 Linux Jar 与本机 Windows Jar 的 12 个文件条目中，11 个（manifest、全部 9 个 `.class`、展开的 TOML、logo）解压大小和 CRC 完全相同；仅纯文本 `assets/serverstasis/lang/en_us.json` 因 Windows 工作副本 CRLF 为 233 字节、Linux CI LF 为 228 字节，导致整包长度差 3 字节与哈希不同。两者语义一致且各在自身平台可重现；下载/校验以官方 Release `.sha256` 为准，本机 Windows 的 `.sha256` 亦与其本地产物一致。
- **发布时尚未做、晚间已部分补测**：真实第三方备份模组、官方 Jar 独立安装、坏 TOML 启动、真实保存 I/O 错误注入已在晚间专项补测中执行；真实客户端登录、多玩家并发、真实磁盘写满/硬件故障、生产大型整合包长期运行仍未测。线上主页保持 V1.2.1 的公开说明与诚实边界，证据和后续建议见 [TEST_PLAN.md](TEST_PLAN.md)。

### 发布后专项补测（2026-12-25 晚间，不改变已发布二进制）

- **官方 Release Jar 独立安装通过**：从官方附件（SHA-256 `56b481…e55b5a`）取 `serverstasis-1.2.1.jar`，作为唯一模组放进全新 NeoForge `21.1.268` installer 安装目录的 `mods/`。21:06:49 真实发现并加载 Jar，21:06:56 日志 `Server Stasis 1.2.1 initialized.`，21:07:13 自动冻结并由钩子触发 `say` 备份标记、status `freezes=1, backups=1, failures=0`，21:07:18 RCON stop 正常退出（exit 0，无 ERROR/FATAL），端口无残留。这补齐了“仅 ModDev `runServer`，未独立安装成品 Jar”的证据缺口。日志 `work/v121-standalone-runserver.log`。
- **Simple Backups 真实集成通过（创建 + 冷却 + 手动恢复）**：选 Modrinth `simple-backups` `1.21-4.0.30`（NeoForge，Apache-2.0，70,269字节，SHA-512 与发布页匹配）。真实帮助确认命令是 `/simplebackups backup start`。配置该命令后，21:09:35 自动冻结触发 SimpleBackups `Backup started...`，21:09:36 `Backup completed in 0.056s`，生成 `world_2026-12-25_21-09-35.zip`：414,780字节、SHA-256 `18fa66954cf5fd6574d0b56a2aa27d1ed79a51b8c87bbf23951d8b46b9ad6159`，ZIP 15条目 CRC 正常。第二次冻结 `freezes=2` 仍因冷却保持 `backups=1`，未重复归档。把原 world 移走后将归档中 world/ 的14个文件（505,519字节）解压到新目录，真实服务器成功 `Preparing level`→`Done (3.084s)!`→RCON stop 并保存，无 ERROR；恢复为手动解压，Simple Backups 该版本未提供恢复命令。日志 `work/v121-backupmod-runserver-correct.log`、`work/v121-backup-restored-runserver.log`。
- **⚠ 新发现缺陷①：错误命令会被误计为成功。** 首次配置错误命令 `backup start`，Minecraft 输出 `Unknown or incomplete command ... backup start<--[HERE]`，但 `performPrefixedCommand` 未抛异常；V1.2.1 输出 `Idle backup command 'backup start' executed. Total backups=1.` 并在 status 计 `backups=1`、消耗冷却。即控制器当前把“未抛异常”当成功，无法识别只发失败消息的命令语法错误。这是已发布 V1.2.1 的真实限制，建议下个补丁在执行前用 Brigadier 解析或捕获失败回执；`backups` 不是第三方备份完成回执。证据 `work/v121-backupmod-runserver.log`。
- **⚠ 新发现限制②：真实保存错误可能被原版吞掉。** 隔离副本将 `world/level.dat` 从21:12:30锁到21:13:25（禁止写入/删除）。21:12:46 预冻结保存出现10次原版 ERROR `Failed to create backup ... retrying k/10`、`Failed to rename ... 另一个程序正在使用此文件`，最后 `aborting, progress might be lost`；控制器未打印预冻结保存失败警告，仍进入 `AUTO_FROZEN`（`freezes=1, failures=0`），未崩溃；锁释放后停服重新成功写出 `level.dat`/`level.dat_old`。说明真实底层错误未必转化为 `saveEverything=false`/异常，单测的失败告警分支不能保证在真实磁盘错误时触发；不能把冻结当成数据完整性保证。日志 `work/v121-fault-save-locked.log`。
- **损坏 TOML 启动实测**：隔离副本写入非法 TOML；NeoForge `21.1.268` 在21:11:27 WARN `Failed to load config ... ParsingException ... Attempting to recreate`，保留原坏文件为 `.bak` 并重建默认配置（delay60/grace120/interval10/backupOnFreeze=false）；服务器21:11:32 Done，控制器 `ACTIVE, configUnavailable=false`，停止保存正常。观察到的恢复来自 NeoForge 配置加载器，不是控制器；先前“启动阶段解析失败无法拦截”的绝对表述据此更新。日志 `work/v121-fault-invalid-toml.stdout.log`。
- **仍未验证**：真实客户端/多玩家、真实磁盘写满或硬件故障、崩溃恢复、200+ 模组共存与长期生产运行；不把上述补测外推为全覆盖。这些补测仅文档留证，不修改已发布 v1.2.1 的源码、二进制或 Release。

---

## 2026-12-24 · 多语言项目主页上线（随 main / Pages）

- 新增公开静态项目主页，默认英文根路径，并提供简体中文、繁體中文、日本語、한국어、Español 五个本地化页面；首次访问可按浏览器语言跳转，手动选择会记忆在 `localStorage`。
- 页面展示两条维护版本线的兼容基线与下载、23 项单测 / 双平台 CI / Jar 校验 / 校验和 / 真实专用服务端冒烟证据，并如实列明尚未人工实测的边界。
- 内置纯前端、缩短时间的控制器状态机演示：玩家离开 → `COUNTDOWN` 进度环 → `AUTO_FROZEN` 冻结计时 → 玩家加入恢复 / 重置；不连接真实服务器，不影响模组运行逻辑。
- 站点由 `site/_build.py` 从单一 HTML 模板与六个 JSON 字典生成；`--check` 逐页校验键、占位符、内联标签与生成物同步；GitHub Actions 在站点变更时校验并通过官方 Pages Actions 部署。
- 品牌主图由模组原始 logo 派生 WebP（约 27/96 KB），运行时零外部字体、零第三方脚本、零 Cookie；支持键盘导航、读屏状态与 `prefers-reduced-motion`。
- 此项仅涉及网站、文档与部署工作流，不修改 Java 模组代码、Gradle 依赖或已发布的 V1.1.0 / V1.2.0 产物。

---

## 2026-12-24 · 1.2.0：可验证、可重现的发布基线

**状态：本地清洁构建、23 个单元测试、主 Jar 校验全部通过；隔离 NeoForge 21.1.268 专用服务端的无玩家冒烟测试通过（自动冻结、冻结后事件仍调度、状态/时长、命令、外部冻结、接管热重载、优雅停服）。真实客户端登录与 200+ 模组共存仍按 `TEST_PLAN.md` 待回归。**

### 背景与恢复范围

接手时 `ServerStasis-1.2.0` 只有 8 个顶层文件：缺少 `src/`、Gradle Wrapper、资源与 CI，且 `gradle.properties` 已把版本推进为 `1.2.0`、`neo_version=21.1.268`。GitHub 远端 `BaodgDDJ/Server_stasis` 的 `main` 完整但停在早期 1.1.0，本地 1.1.0 则包含六轮稳定性修订。1.2.0 因此取三者之长：远端完整仓库卫生/资源、本地已验证的稳定性源码、本地已有的 1.2.0 版本配置。

### 恢复与版本对齐

- 从远端完整工程恢复 `src/main/resources/serverstasis/logo.png`、语言资源、`LICENSE.txt`、`.gitignore`、`.gitattributes`、完整 Wrapper 与 `.github/workflows/build.yml`。
- 保留本地 1.1.0 的 `ServerStasis` / `StasisConfig` / `StasisController` 六轮修订作为 1.2.0 源码基线；没有回退到远端较旧的早期实现。
- 版本统一为 `1.2.0`：Java 类注释与启动日志、模板展开结果中的 `version="1.2.0"`、清单 `Implementation-Version: 1.2.0`、文档与测试计划。`gradle.properties` 的 `mod_version` 是元数据版本的单一来源。
- 元数据模板改用 `${mod_version}` 等占位符，保留 `displayTest="IGNORE_ALL_VERSION"`、`acceptedVersions="*"`、`environment="SERVER"`，声明 NeoForge `[21.1.0,)`、Minecraft `[1.21.1,1.22)`；移除旧模板的硬编码版本。
- 清理语言文件里从 MDK 残留的“Example Mod Tab”“Log Dirt Block”等无效键，只保留三个模组配置界面的标题。
- Gradle Wrapper 固定为 `8.14.3` 并加入官方 `distributionSha256Sum=bd71102213493060956ec229d946beee57158dbd89d0e62b91bca0fa2c5f3531`；构建保持 JDK 21，`gradle.properties` 不提交机器相关 JDK/代理路径。

### 代码变更（不改变既有功能契约）

| 编号 | 内容 | 位置 |
|---|---|---|
| U | 新增 `StasisHost` 端口与 `StasisSettings` 不可变快照；控制器注入 `LongSupplier` 时钟和配置源，`MinecraftServer` 仅由 `MinecraftHost` 适配层接触。状态机可在普通 JVM 上确定性测试 | `StasisController` / `StasisHost.java` / `StasisSettings.java` |
| V | 修复事件总线注销错误：旧 `stop()` 注销的是未被注册的控制器对象；现在 `onServerStopped` 注销实际注册的 `ServerStasis` 实例并保证清理控制器 | `ServerStasis.onServerStopped()` / `StasisController.stop()` |

`StasisController` 的六轮行为修正（A–T）全部保留：外部冻结策略、倒计时重置、启动保护期、不可变配置快照、命令返回值、冻结时长累计、失败退避等逻辑未改写。日志器改为控制器自己的 SLF4J logger，消息前缀仍为 `[ServerStasis]`。

### 测试与质量门禁

- 新增 `src/test/java/com/hro/serverstasis/StasisControllerTest.java`：JUnit Jupiter 5.11.4，**23 个测试**，使用伪时钟、伪主机和可变配置源，不需要启动 Minecraft。覆盖：T7/T8 零延迟与零保护期、检查周期、空服倒计时、登录解除自有冻结、同一时间段只统计一次冻结时长、`respectManualFreeze` 两种策略在空服/有人下的行为、禁用/重新启用重置倒计时、重复启用不清计时、配置首次失败与旧快照保留及恢复、保存返回失败/抛异常仍继续冻结、冻结失败退避重试、快速进出活动宽限、外部解冻清理所有权、冻结中增大保护期、命令边界、正常停止与停止异常后的清理。
- `build.gradle` 增加 `test`（`useJUnitPlatform()`、失败输出完整异常与用例状态）和 `verifyJar`；`check` 依赖 `verifyJar`，所以 `build` 必须通过测试和产物校验。
- `verifyJar` 实检主 Jar 文件名、大小、ZIP 可读性、必需条目（Manifest、展开后的元数据、入口/配置/控制器/端口/设置类、logo、语言文件）及关键元数据值；残留 `${...}` 会失败；通过后写出 `sha256sum -c` 兼容的 `.sha256`。
- 启用 `withSourcesJar()` 生成源码包；所有归档 `preserveFileTimestamps=false`、`reproducibleFileOrder=true`。
- CI 改为 Ubuntu + Windows 矩阵，运行 `clean build --no-daemon --stacktrace`；成功上传 Jar、源码 Jar 与校验和，失败额外上传报告；`v*` 标签在两个平台均成功后校验 `v${GITHUB_REF_NAME} == v<mod_version>` 并自动创建带附件的 GitHub Release。工作流最小权限：顶层 `contents: read`，仅 release job 提权到 `contents: write`。

### 构建验证记录

- 日期/环境：2026-12-24，Windows 11，Microsoft JDK `21.0.13.1+2-LTS`，Gradle `8.14.3`，NeoForge `21.1.268`。
- 命令：`gradlew.bat clean build --no-build-cache --rerun-tasks --console=plain`（本机因官方 Maven 不可达，临时加本机 Gradle init 脚本把 NeoForged 仓库重定向到官方 CDN 镜像并经本机代理访问 Maven Central；这些机器相关设置未提交仓库）。
- 结果：`BUILD SUCCESSFUL`；23/23 单元测试 PASSED；`verifyJar` 通过；两次独立清洁构建主 Jar 的 SHA-256 完全一致。
- 主产物：`serverstasis-1.2.0.jar`，1,582,670 字节；SHA-256 `4a87e402966788b183931b834217bfdd4a28ec284ed61d573cf51696b86b3329`。
- 附加产物：`serverstasis-1.2.0-sources.jar`、`serverstasis-1.2.0.jar.sha256`。
- 未完成验证：真实客户端登录后的自动恢复链路、真实存档故障/磁盘只读、真实玩家快速进出事件、损坏 TOML 启动、与 200+ 模组共存仍需按 `TEST_PLAN.md` 实机回归。

### 隔离专用服务端实机冒烟（2026-12-24）

- 环境：`gradlew.bat runServer` 启动真实 NeoForge `21.1.268` Dedicated Server（Minecraft `1.21.1`），JDK 21，开发世界仅用于本次测试；服务端仅绑定 `25575`，临时本机 RCON `25576`，测试配置 `startupGraceSeconds=8`、`emptyDelaySeconds=8`、`stateCheckIntervalSeconds=5`、`debug=true`。测试世界、RCON 配置与日志均在 `.gitignore` 的 `run/` 下，不进入提交。
- 模组真实加载：日志出现 `[ServerStasis] Server Stasis 1.2.0 initialized.` 与 `Controller started.`；无 `NoSuchMethodError`/链接错误（编译使用 NeoForge `21.1.268`）。
- **T1（P0）通过**：空服先经历 8 秒启动保护期，再倒计时 8 秒，于 `18:17:38.814` 输出 `World frozen. Total freezes=1.`（已实际保存三个维度）。冻结后控制器仍每 5 秒进入 `reconcile()`：`18:17:43.789`、`18:17:48.790`、`18:17:53.838`、`18:17:58.889` 持续输出 `state=AUTO_FROZEN, frozen=true, ownsFreeze=true`，证明 `ServerTickEvent.Post` 在 `tick freeze` 状态下仍被触发，无需降级到 `Pre`。
- **T3 / T7 / T8 / T19 实机部分通过**：自动冻结与倒计时符合配置；RCON `stasis status` 从 `currentFrozenSeconds=2,totalFrozenSeconds=2,freezes=1` 到 2 秒后 `currentFrozenSeconds=4,totalFrozenSeconds=4`；`stasis resume` 后输出 `World resumed after 20 seconds.`，状态回 `ACTIVE`、`frozen=false`、`ownsFreeze=false`，当前清零而累计保留 20。
- **T5 命令实机通过**：RCON 执行 `/stasis status`、`/stasis resume`、`/stasis disable`、`/stasis enable`，返回文本和状态变化符合预期；禁用 6 秒期间保持 `state=DISABLED, enabled=false, frozen=false`，不自动冻结；重新启用后完整等待新一轮倒计时，于 `18:18:39.194` 第二次冻结，18:18:46 状态 `currentFrozenSeconds=6,totalFrozenSeconds=27,freezes=2`，证明累计不重复、不丢失。
- **T17 外部冻结显示实机通过**：`stasis resume` 后由 RCON 执行原版 `tick freeze`，状态为 `state=EXTERNAL_FROZEN, frozen=true, ownsFreeze=false, freezes=1`；等待 5 秒后 `currentFrozenSeconds` 仍为 0、`totalFrozenSeconds` 保持 20，管理员冻结不计入本模组时长。
- **T4 实机通过**：自有冻结 30 秒后由管理员 `tick unfreeze`，次日志出现 `External unfreeze detected, clearing ownership.`，随后状态 `COUNTDOWN, frozen=false, ownsFreeze=false, currentFrozenSeconds=0,totalFrozenSeconds=30`，累计保留且重新计时。
- **T4b / T6 有效热重载实机通过**：运行中把 `respectManualFreeze` 由 `true` 改为 `false` 并触发热重载（当时世界由管理员 `tick freeze` 外部冻结），控制器在后续检查中自动解除外部冻结，状态回 `ACTIVE, frozen=false, ownsFreeze=false`；之后进入 `COUNTDOWN` 并输出 `freezing in 60 seconds`，没有立即重新冻结。重载后的 `emptyDelaySeconds=60` 也生效。
- **T11 实机通过**：RCON `stop` 触发优雅停服，日志输出 `Stopping. Freezes=2, failures=0.`（第二次独立运行输出 Freezes=1），世界保存完成并正常退出；两次运行均未出现 `[Server thread/ERROR|FATAL]`、tick 异常或崩溃报告。前两次因终端 Ctrl+C 的非正常中断不计入验收，最终证据取 RCON `stop` 的干净运行。
- 仍待实机：真实客户端登录自动恢复（T2/T4c）、真实存档 I/O 故障（T9 真实部分）、真实玩家快速进出（T10 真实部分）、完整冻结矩阵客户端侧（T14 真实部分）、损坏 TOML 启动（T6b 后半）、200+ 模组共存（T13）。单元测试与上述冒烟不等同于这些项目已通过。

### 升级说明

- 命令名称、权限等级、配置文件名与配置键、状态语义与 1.1.0 相同。
- 1.2.0 构建基线为 NeoForge `21.1.268`，声明兼容 NeoForge `21.1.0+`、Minecraft `1.21.1`；仅服务端，无需客户端安装。
- 构建工具需 JDK 21；旧版硬编码的 JDK 路径已不再存在于仓库中。

---

## 2026-12-23 · 1.1.0 历史：阶段 6（第六轮审查修正合入）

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

- [x] 本地 JDK 21 执行 `./gradlew build` 验证编译（最终由 1.2.0 的清洁构建、23 项单测与 Jar 校验完成）
- [ ] 测试服实测 `ServerTickEvent.Post` 在冻结状态下是否触发（P0）
- [ ] 实测玩家进入自动恢复链路
- [ ] 实测外部 `/tick unfreeze` 后的状态清理
- [ ] 实测配置热重载：删除/损坏 toml 后服务器不崩
- [ ] 实测 `startupGraceSeconds` / `respectManualFreeze` / `stateCheckIntervalSeconds` / `debug` 生效
- [ ] 实测 `respectManualFreeze=false` 解除外部冻结后不会立即重新冻结
- [ ] 实测 `enabled=false` 时玩家仍能进入已冻结的世界
- [x] 第六轮审查及 P1/P2 修正合入
- [ ] 实测 T14～T19（见 TEST_PLAN.md）
