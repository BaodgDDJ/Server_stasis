# Server Stasis 1.2.2 测试计划

> 说明：本文件用于持续跟进测试进度。每完成一项请把 `[ ]` 改成 `[x]`，
> 并在「实测记录」里补上日期、现象与结论。需要我协助时直接说一声。

---

## 1.2.2 修复补丁验证快照（2026-12-26，已正式发布为 GitHub Latest）

> 范围：针对 2026-12-25 晚 V1.2.1 发布后实测发现的两项限制——错误/拒绝命令被误计为备份成功，以及原版保存错误可能被 `saveEverything` 布尔吞掉。V1.2.2 不新增配置键，不改变默认冻结策略。**本快照记录本机源码/测试/真实回归，并已补入远端 PR、CI、tag、官方 Release 附件与线上主页验收；已正式发布为 GitHub Latest。** 历史 V1.2.1、1.2.0 证据保留在下方。

### 设计变更与验收标准

| 修复 | 实现 | 验收标准 |
|---|---|---|
| 备份命令接受确认 | `StasisHost.runConsoleCommand` 返回 boolean；`MinecraftHost` 用 `CommandSourceStack.withCallback` 绑定 `CommandResultCallback`，由 `onResult(success,result)` 捕获真实接受结果 | 错误/被拒绝命令返回 false：只 WARN，不增加 `backups`、不设置 `lastBackup`/不启动冷却、不解冻、不改 failures；之后被接受可立即在下一冻结执行；异常同样不启动冷却 |
| 保存目标风险探测 | `StasisHost.probeSaveTargets()`；真实端在世界目录创建临时文件实际写1字节并清理，再以 `FileChannel.open(path, WRITE)` 不截断探测 `level.dat` 与存在的 `level.dat_old`；控制器保存前调用 | 返回非空诊断或探测异常：发出专属 readiness WARN、`saveWarnings` 递增、仍尝试保存并冻结；`saveEverything` false/throw 也递增 `saveWarnings` 且保留 WARN；不改变状态机 ownership/failures |
| 可观测性 | `/stasis status`、`Stopping` 日志新增 `saveWarnings`；备份日志改为 `accepted by Minecraft`/`rejected by Minecraft` | 旧字段保留，`backups` 表示回调接受的次数，`saveWarnings` 独立于 `failures`；探测通过不宣称存档/备份必然完整 |

### 已实际执行的本机检查

| 检查 | 命令/范围 | 结果 |
|---|---|---|
| 控制器单元测试（新增3） | `gradlew.bat test`；JUnit Jupiter 5.11.4；伪时钟/伪主机 | **33 / 33 PASSED**：拒绝命令不计成功不耗冷却、下一冻结成功可执行；probe 返回问题仍保存且 `saveWarnings=1`；probe 抛异常仍保存且 `saveWarnings=1`；保存 false/throw 断言 `saveWarnings=1` |
| 生成版本守卫 | `BuildInfoTest`；Gradle `serverstasis.expectedVersion` | **1 / 1 PASSED**：生成 `BuildInfo.VERSION=1.2.2` 与 project.version 一致 |
| 无缓存清洁编译与门禁 | `gradlew.bat clean check --no-daemon --offline --console=plain --init-script <本机镜像>`；Windows/JDK21/Gradle8.14.3/NeoForge21.1.268 | 初检 **BUILD SUCCESSFUL**（13s）；`generateBuildInfo`/`generateModMetadata`/compile/test/verifyJar 通过，无编译错误/警告 |
| 可重现双轮清洁构建 | 连续两轮 `clean build --no-daemon --offline --no-build-cache --rerun-tasks`；再次运行全部测试、verifyJar、jar、sourcesJar | **两轮均 BUILD SUCCESSFUL**（均 exit0）；每轮34项测试全部通过，本机Windows主 Jar均1,587,028字节、SHA-256均为 `4ebf66d68572d4ac6fa4e2e78eb2dad96af58471f429b25ee5f96c9b2d5a8020`；源码Jar1,579,973字节与校验和生成。`v122-repro-build1.log`、`v122-repro-build2.log`。官方 Ubuntu CI 主 Jar 较小3字节见下，差异仅文本换行 |
| 真实错误命令回归 | 独立 NeoForge21.1.268 安装 `work/standalone-server-v122-regression`，mods 放本机V1.2.2 Jar + Simple Backups `1.21-4.0.30`；配置错误 `backupCommand="backup start"`、`saveBeforeFreeze=false`、delay3/grace0/interval5/debugtrue、cooldown3600 | 08:37:56 冻结后原版输出 `Unknown or incomplete command ... backup start<--[HERE]`；V1.2.2 立即 WARN `Idle backup command 'backup start' was rejected by Minecraft; ... Total backups unchanged=0; cooldown not started.`；08:38:02 RCON status `AUTO_FROZEN, freezes=1, failures=0, backups=0, saveWarnings=0`；无任何归档。**错误命令误计成功已修复** |
| 真实正确命令/冷却回归 | 保持服务器运行，将配置热改为 `simplebackups backup start`（真实命令由 `/help simplebackups` 确认）；RCON `tick unfreeze` 触发第二、第三次冻结 | 08:38:11 `World frozen. Total freezes=2.` 后 V1.2.2 `accepted by Minecraft. Total backups=1; cooldown started.`；SimpleBackups `Backup started...`、`Backup completed in 0.060s (387.0 KB / 387.0 KB)`，归档396,362字节；08:38:16 status `freezes=2, backups=1`。08:38:32 第三冻结 status `freezes=3, failures=0, backups=1, saveWarnings=0`，`simplebackups/world/` 仍仅1归档 `world_2026-12-26_08-38-11.zip`。证明拒绝未消耗冷却、正确命令正常备份、成功后冷却生效。RCON stop 后任务 exit0 |
| 真实锁文件保存风险回归 | 同 V1.2.2 回归实例重启，但重置配置 delay12/grace0/interval5/debugtrue/`saveBeforeFreeze=true`/`backupOnFreeze=false`；08:38:59.013–08:39:54.053 外部进程以 `FileShare.Read` 锁 `world/level.dat` | 08:39:15 V1.2.2 在调用原版保存前即 WARN：`Pre-freeze save readiness warning: level.dat write probe failed (FileSystemException: ...另一个程序正在使用此文件，进程无法访问...). Save may fail or be incomplete; continuing to freeze. Check disk health, permissions and backups. saveWarnings=1.`。随后原版按预期重复报重命名失败并 `aborting, progress might be lost`，仍进入 `World frozen`。08:39:27/08:39:57 RCON status 均为 `AUTO_FROZEN, frozen=true, ownsFreeze=true, freezes=1, failures=0, backups=0, saveWarnings=1`；探针 `.serverstasis-save-probe-*` 残留0；锁释放后 stop 于08:39:57 记录 `Stopping. Freezes=1, failures=0, backups=0, saveWarnings=1.` 并正常保存退出。**新增风险提示在真实 I/O 错误上可见且不阻断冻结** |

> 原始本机日志（未提交）：`work/v122-check-initial.log`、`work/v122-regression-rejected-then-accepted.log`、`work/v122-rcon-after-reject.log`、`work/v122-rcon-second-freeze.log`、`work/v122-rcon-third-freeze-stop.log`、`work/v122-save-probe-locked.log`、`work/v122-rcon-save-warning*.log`、`work/v122-lock-held.txt`。两轮真实回归服务器均优雅退出，端口无残留。

### 1.2.2 远端 CI、Release 与线上验收（2026-12-26）

| 检查 | 运行/对象 | 结果 |
|---|---|---|
| PR 双平台构建 | PR #7 head `60a1ab4`；[Build 51872881516](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51872881516) | completed/success：Ubuntu、Windows 均通过；含34测试、verifyJar |
| PR 站点校验 | [Deploy website 51872881426](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51872881426) | completed/success：Validate multilingual site 通过；部署 job 正确 skipped |
| 合并后 main 构建 | `ec61636`；[Build 51873039631](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51873039631) | completed/success：Ubuntu、Windows 通过 |
| 合并后 Pages 部署 | [Deploy website 51873039623](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51873039623) | completed/success：Validate 与 Publish to GitHub Pages 均成功 |
| 标签构建与发布 | annotated tag `37b9fe2d3d0a837b5129f3286b4d7a9b9f56dda7` → `ec61636`；[Build 51873211734](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51873211734) | completed/success：Ubuntu、Windows、Publish tagged release 三 job 均成功；Release v1.2.2 于 2026-12-26 00:50:12 UTC 发布，非 draft/非 prerelease；API `releases/latest=v1.2.2` |
| 官方附件独立校验 | 下载至 `work/release-v1.2.2-assets` 后校验 SHA-256、API digest、ZIP CRC、metadata | **通过**：主 Jar 1,587,025字节 / SHA-256 `e537209d150694fd26bf171380f120fd092680d0391687abaf104b2af27f5c40`；源码 Jar 1,579,892字节 / `2341e7b1fb0ad40473b29025406627ee74410ef4a07497eb4cafa59b30d69785`；`.sha256` 文件与主 Jar 实测一致；ZIP 20条目无损坏，`version="1.2.2"`、`environment="SERVER"`、BuildInfo/类/logo/语言齐全 |
| 跨平台差异 | 官方 Ubuntu Jar 与本机 Windows 重建 Jar 逐条目 | 12文件中11个大小/CRC相同；仅 `assets/serverstasis/lang/en_us.json` CRLF 233字节 vs LF 228字节，导致整包长度差3及哈希不同；各自语义一致且本平台可重现。官方校验以 Release `.sha256` 为准 |
| 线上六语言页面 | HTTP GET六个路由，并与本地生成页换行归一比较；真实 Edge 打开线上中文页检查 | 六语全部 HTTP200、内容与本地一致；页面显示 `v1.2.2`、34/34、最新版卡/下载/校验/说明链接指向 v1.2.2；旧 v1.2.0/v1.2.1 文案无残留；真实浏览器 JS/图片正常、零运行时错误/第三方资源。完整线上实测详情见发布后文档提交 |

### 1.2.2 发布后追加验证与仓库加固（2026-12-26 晚）

| 检查 | 对象/方法 | 实际结果 |
|---|---|---|
| 官方 Ubuntu Jar 独立回跑 | `work/standalone-server-v122-official-linux/`；全新独立 NeoForge21.1.268 + 官方附件 `e537209d…f5c40` + SimpleBackups `21-4.0.30`；delay3/grace0/interval5/saveBeforeFreeze=true/backupOnFreeze=true/正确命令/cooldown3600 | 21:55:29 ModDiscoverer 真实发现 `serverstasis-1.2.2.jar`；21:55:40 `Server Stasis 1.2.2 initialized.`；21:55:49 `Done (5.405s)!`、RCON/controller started；21:56:00 `World frozen. Total freezes=1.`→`accepted by Minecraft. Total backups=1; cooldown started.`→SimpleBackups `Backup completed in 0.065s (421.4 KB / 421.4 KB)`；归档 `world_2026-12-26_21-56-00.zip` 431,508字节，SHA-256 `9d25f36e5bf8d58f16ff0dc1a294f10ce246480924a0f619e6248f4bfd618716`；21:56:13 RCON status `AUTO_FROZEN, frozen=true, ownsFreeze=true, freezes=1, failures=0, backups=1, saveWarnings=0`；21:56:16 stop，任务 exit0，实际日志无 ERROR/FATAL/Exception。日志 `work/v122-official-linux-runserver.log`、`v122-official-linux-stop.log` |
| 连续12轮真实自动冻结/备份 soak（官方 Ubuntu Jar） | 同一独立实例重启；serverstasis `backupCooldownSeconds=0`/delay3/grace0/interval5/debugfalse/saveBeforeFreeze=true/backupOnFreeze=true/正确完整命令；SimpleBackups `FULL_BACKUPS`、`backupsToKeep=10`、`maxDiskSize=25 GB`；测试驱动 `work/tools/rcon_soak_v122.py` 每轮发送一次 RCON `tick unfreeze`，轮询 `/stasis status`，并等待 SimpleBackups 真实落盘/保留数量稳定后才进入下一轮 | **12轮全部满足断言**：每轮 `state=AUTO_FROZEN, frozen=true, ownsFreeze=true, freezes=backups=轮次, failures=0, saveWarnings=0`；磁盘归档数从开始前1份、每轮+1，到第10轮起稳定为10份（最终已执行本轮12次新建，保留策略保留10份）。RCON status 最终 `AUTO_FROZEN, freezes=12, failures=0, backups=12, saveWarnings=0`；驱动记录逐轮时间/最新归档 `work/v122-official-soak-driver.log`、`work/v122-official-soak-summary.json`，服务日志 `work/v122-official-soak-runserver.log`，完成后由驱动 RCON stop。约2分钟加速循环，不等同于数小时/数天生产 soak 或真实客户端会话 |
| 第二款真实备份模组有限抽查（Advanced Backups 3.7.1，官方 Jar） | Modrinth `advanced-backups`/`Jrmoreqs`，文件 `AdvancedBackups-neoforge-1.21-3.7.1.jar` 335,656字节，BSD-3-Clause，Modrinth SHA1/SHA512匹配，SHA-256 `50a3699f05952035bbbd2b5f3e9e11fcc43bfc9d5fee8c104b4ed7b32ef496be`；独立目录 `work/standalone-server-abackups-3.7.1-compat`，官方V1.2.2 + 此模组；Stasis delay5/interval5/debugtrue/saveBeforeFreeze=true/cooldown3600，初始 `backupOnFreeze=false` 后热改为 `true`、命令 `backup start` | 22:02:44 ModDiscoverer发现两模组；22:03:01 `Done (4.282s)!`、Advanced Backups Config loaded、controller started；`/help backup`真实返回 `/backup start`等。首次冻结22:03:11时status `freezes=1, backups=0`未擅自触发。修改配置后RCON `tick unfreeze`，22:03:31检测外部解冻，22:03:36第二冻结并记录 `Idle backup command 'backup start' accepted by Minecraft. Total backups=1; cooldown started.`；Advanced Backups随即 `Preparing differential backup`、`Backup in progress`，真实生成 `backups/world/differential/backup_2026-12-26_22-03-36-full.zip`：339,574字节、SHA-256 `3a878090de6aebedc9ee9a79d162943d9fe5d5aef3dc15f6bca7a4bffdf9a0dc`、13条目（level.dat/entities/region/data等）、ZIP `testzip()`无损坏；manifest.json 1205字节记录full backup与13文件哈希。22:04:01第三冻结冷却内，22:04:08 status `freezes=3, failures=0, backups=1, saveWarnings=0`，归档仍仅1份；stop退出0、日志0 ERROR/FATAL、无残留监听。**未验证后续增量、自动计划隔离、恢复工具或其他版本**；不能把接受次数当此异步模组完成回执。日志 `work/abackups-3.7.1-*.log` |
| Windows 重建与官方产物哈希统一 | 后续 `main` 的 `.gitattributes` 固定 `src/main/java/**/*.java` 与 `src/main/resources/**/*.json` 为 LF；在 Windows 工作副本重新检出这些文件，连续两轮 `clean build --no-daemon --offline --no-build-cache --rerun-tasks` | 属性检查 `text=set, eol=lf`；资源 228字节/0 CRLF，5个主 Java 文件全部0 CRLF；两轮均 BUILD SUCCESSFUL、34/34通过、verifyJar通过；主 Jar **1,587,025字节 / `e537209d150694fd26bf171380f120fd092680d0391687abaf104b2af27f5c40`**，源码 Jar **1,579,892字节 / `2341e7b1fb0ad40473b29025406627ee74410ef4a07497eb4cafa59b30d69785`**，`.sha256` 89字节且 digest `e42f6ff8…81d7`，三者与官方 Release 附件逐字节相同。日志 `work/v122-canonical-build1.log`、`v122-canonical-build2.log`。只改版本库属性，未改 tag/Release 二进制 |

> **GitHub 实际双平台 CI 产物核对（PR #9 初始 head `9fb49d9`）**：[Build 51958611535](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51958611535) Ubuntu job `160646501723`、Windows job `160646501995` 均 success。下载两平台上传的artifact（Ubuntu `17916550694`、Windows `17915837162`，各外层zip 3,165,408字节）并解包：两边内层交付物逐字节相同，且等于正式 Release v1.2.2 附件——主 Jar 1,587,025字节 / `e537209d150694fd26bf171380f120fd092680d0391687abaf104b2af27f5c40`；源码 Jar 1,579,892字节 / `2341e7b1fb0ad40473b29025406627ee74410ef4a07497eb4cafa59b30d69785`；`.sha256` 89字节、内容均 `e537209d…f5c40  serverstasis-1.2.2.jar\n`。外层GitHub artifact zip哈希不同（SHA-256 `acc3db5f…071a` / `a94e9c16…07e3`）是上传包装元数据，不是交付Jar差异。证据在内部 `work/ci-pr9-ubuntu`、`work/ci-pr9-windows`。这证明 LF 属性在真实 GitHub Windows runner 生效；未重写 Release。

> 追加验证的隔离测试环境：所用官方回跑、soak 与 Advanced Backups 三个服务器实例均已优雅退出，端口无残留；未派生任何新子代理。Soak 驱动/日志/SHA 与官方下载都在内部 `work/`，不作为正式 Release 资产或提交进仓库。

### 1.2.2 边界与未验证

- 没有新增或重命名 TOML 键；已有 V1.2.1 配置可直接沿用。新增的 `saveWarnings` 是状态输出，不要求改配置。
- `backups` 是 Minecraft 命令回调确认接受的次数，仍不等于第三方异步备份完成/可恢复；Simple Backups 在派发约1秒内自行完成，控制器不等待也不需要等待它。`saveWarnings` 是保存前可写性探测与保存 API 返回的风险信号，**不是存档校验器或备份**；未告警不代表未来一定无 I/O 错误。探测临时文件若删除失败不会阻断冻结。
- 已实测 Simple Backups `1.21-4.0.30` 的创建/手动恢复与 V1.2.2 回调/冷却，并对 Advanced Backups `3.7.1` 做了有限触发/首次full归档/冷却抽查（未测其增量、自动计划隔离或恢复）；更广备份模组矩阵、真实客户端/多玩家、真实磁盘写满/硬件损坏、崩溃恢复、200+模组/长期生产运行仍未验证。不得将本机验证写成生产全覆盖。

---

## 1.2.1 验证快照（2026-12-25，历史；现为上一版本）

> 范围：在 `release/v1.2.1`（从 `main` ccaa01a 出发）上叠加空闲备份、`BuildInfo` 生成与活动保护窗状态修正。先完成本地证据，再推送分支 PR #4 → 双平台 CI → 合并 `1faad32` → annotated tag `v1.2.1` → 标签驱动 Release；以下区分「本机 Windows 实际执行」「远端 Linux/Windows CI 实际执行」「官方 Release 附件独立下载校验」，历史 1.2.0 证据保留在本节之后。

### 已实际执行的检查

| 检查 | 命令/范围 | 结果 |
|---|---|---|
| 控制器单元测试 | `gradlew.bat test`；JUnit Jupiter 5.11.4；伪时钟/伪主机 | **30 / 30 PASSED**（原 23 项 + 7 项空闲备份/状态语义） |
| 生成版本守卫 | `BuildInfoTest`；Gradle 注入 `serverstasis.expectedVersion` | **1 / 1 PASSED**：生成的 `BuildInfo.VERSION` 与 `project.version` 一致 |
| 无缓存清洁构建（两轮） | `gradlew.bat clean build --no-daemon --offline --no-build-cache --rerun-tasks --console=plain --init-script <本机镜像脚本>`；Windows、Microsoft JDK 21.0.13.1、Gradle 8.14.3、NeoForge 21.1.268 | **两轮均 BUILD SUCCESSFUL**（17s / 13s）；均执行 `generateBuildInfo`、`generateModMetadata`、编译、全部测试、`verifyJar`、`jar`、`sourcesJar` |
| 产物门禁 | `verifyJar` | **通过**：主 Jar 1,584,735 字节；`META-INF/neoforge.mods.toml` 中 `version="1.2.1"`、`environment="SERVER"`；清单 `Implementation-Version: 1.2.1` 与 `Implementation-Title: Server Stasis`；`BuildInfo.class`、模组入口/配置/控制器/主机端口/设置类、logo、`en_us.json` 齐全 |
| 独立 ZIP 与元数据检查 | Python `zipfile.ZipFile.testzip()`、逐条目读取、`en_us.json` JSON 解析、`neoforge.mods.toml`/`MANIFEST.MF` 读取 | **通过**：ZIP 无损坏，资源非占位且成员完整；`serverstasis-1.2.1-sources.jar` 同时生成 |
| 主 Jar 校验和 | Gradle 写出 `.sha256`；独立 Get-FileHash SHA-256 比对 | **通过**：`4143a5e3ba425067112dfb723302d3be3ce83e0959b008195b5aed0ccac7c781`，校验和文件格式 `hash  filename` 兼容 `sha256sum -c` |
| 可重现性 | 两轮均 `clean build --no-build-cache --rerun-tasks` 后比较主 Jar | **通过**：两次大小均为 1,584,735 字节，SHA-256 完全相同 |
| 远端 PR CI（Ubuntu + Windows） | PR #4 head `80e5c0a`；[Build 51770184803](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770184803) | **completed/success**；矩阵 Ubuntu、Windows 均通过（`clean build --no-daemon` 包含31测试与 verifyJar） |
| 合并后 main CI（Ubuntu + Windows） | merge `1faad32`；[Build 51770493237](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770493237) | **completed/success**；Ubuntu、Windows 均通过；Release job 正确 skipped |
| 标签构建与 GitHub Release | annotated tag `ce9a6cfa41d29d75aaeeb479bcfce8934dcc1330` → `1faad32`；[Build 51770721164](https://github.com/BaodgDDJ/Server_stasis/actions/runs/51770721164) | **completed/success**：Build Ubuntu、Build Windows、Publish tagged release 三个 job 均成功；Release v1.2.1 于 10:30:50 UTC 发布，非 draft/非 prerelease |
| 官方 Release 附件独立下载验证 | 下载至 `work/release-v1.2.1-assets` 后算 SHA-256、检查 API digest、ZIP testzip、逐条目 CRC、metadata | **通过**：官方 `serverstasis-1.2.1.jar` 1,584,732 字节 / `56b481b7560b587800a8a737f9bad4f61e50434d8bb3886e0c1bf56be6e55b5a`；`.sha256` 内容一致；源码 Jar 1,578,474 字节 / `d1f20d34ab0c8e0eeab95ab2801c6bc6027726e688022c0075a566121c4e5d76`；ZIP 无损坏且元数据 version1.2.1 / SERVER |
| 跨平台产物差异定位 | 对比官方 Linux Jar 与本机 Windows Jar 的 ZIP 条目大小/CRC | 12 个文件中 11 个完全相同；唯一差异为纯文本 `assets/serverstasis/lang/en_us.json` 的 LF（228 字节）vs Windows CRLF（233 字节）；无类/资源语义差异，各自在本平台可重现，官方校验以 Release `.sha256` 为准 |
| 真实专用服务端冒烟 | `gradlew.bat runServer --offline --no-daemon --init-script <本机镜像脚本>`；JDK 21、NeoForge 21.1.268 / Minecraft 1.21.1、隔离开发世界、RCON 127.0.0.1:25576；无客户端 | **通过**：真实模组初始化 1.2.1；首次自动冻结后执行配置的 `say` 命令且仅一次；`/stasis status` 报 `backups=1`；外部解冻后再次冻结 `freezes=2` 但冷却内跳过备份；RCON `stop` 优雅退出，退出码 0，端口无残留 |

> 网络说明：来访 Copilot 的失败是沙箱禁止 daemon IPC/写缓存、隔离后不能下载，以及 raw 离线时仓库 URL 与缓存键不一致；并非源码编译错误。本机使用已缓存依赖 + 仅本机的 NeoForged CDN 镜像 init 脚本离线完成。该脚本、绝对 JDK 路径、RCON 端口/密码与 `run/` 均不写入仓库。

### 真实专用服务端空闲备份记录（2026-12-25）

- 启动方式：在隔离 worktree `work/ServerStasis-1.2.1-dev` 执行 `gradlew.bat runServer --offline --no-daemon --init-script <本机镜像脚本>`。真实 JVM/NeoForge 事件链和开发世界；`run/` 被 `.gitignore` 忽略并仅保留于本机 worktree。注意这是 ModDev runtime 类路径冒烟，不是把成品 Jar 单独装入第三方生产服；成品完整性由 `verifyJar`/独立检查保证。
- 专用测试配置（只在隔离 `run/config/serverstasis-common.toml`）：`enabled=true`、`emptyDelaySeconds=3`、`startupGraceSeconds=0`、`stateCheckIntervalSeconds=5`、`saveBeforeFreeze=true`、`respectManualFreeze=true`、`debug=true`、`backupOnFreeze=true`、`backupCommand="say [IdleBackup] marker-fired-after-freeze"`、`backupCooldownSeconds=3600`。其余设置与真实服务端配置同表；测试用短延迟/冷却便于观察，生产默认仍为60/1800且开关默认关闭。
- 原始日志：`work/v121-runserver.log`、`work/v121-rcon-evidence.log`（均未提交）。

| 时间（HKT） | 操作/现象 | 结果与判定 |
|---|---|---|
| 16:44:02 | 模组构造初始化 | `[ServerStasis] Server Stasis 1.2.1 initialized.`，证明 `BuildInfo.VERSION` 与实际构建版本一致 |
| 16:44:10.xxx | Dedicated Server 启动完成 | `Done (4.328s)!`；RCON 监听 `0.0.0.0:25576`；`Controller started.` |
| 16:44:15 → 16:44:20 | 空服判定、保存、冻结 | 5 秒评估周期起 `Server empty, freezing in 3 seconds.`；下一周期先保存全部维度，随后 `World frozen. Total freezes=1.` |
| 16:44:20 | 首次冻结后立即派发备份命令 | Minecraft 输出真实控制台 `[Server] [IdleBackup] marker-fired-after-freeze`；控制器 `Idle backup command 'say [IdleBackup] marker-fired-after-freeze' executed. Total backups=1.`；**T20a 通过** |
| 16:44:25…40 | 冻结期间继续评估 | 每 5 秒 `state=AUTO_FROZEN, players=0, frozen=true, ownsFreeze=true`；备份未重复执行 |
| 16:44:44 | RCON `stasis status` | `state=AUTO_FROZEN, enabled=true, frozen=true, ownsFreeze=true, players=0, freezes=1, failures=0, backups=1, currentFrozenSeconds=23, totalFrozenSeconds=23, frozenSeconds=23`；新字段与兼容字段均正确 |
| 16:44:44 | RCON `tick unfreeze`（管理员外部解冻） | 返回 `The game is running normally`；16:44:45 控制器 `World resumed after 25 seconds.`、`External unfreeze detected, clearing ownership.`，随后重新 `Server empty, freezing in 3 seconds.`；**外部解冻恢复/重新计时无回归** |
| 16:44:50 | 第二次自动冻结 | 先保存，再 `World frozen. Total freezes=2.`；因距 16:44:20 首次成功备份仅30秒且冷却3600秒，未再次派发命令；**T20b 冷却跳过通过** |
| 16:44:56 | RCON `stasis status` | `state=AUTO_FROZEN, frozen=true, ownsFreeze=true, players=0, freezes=2, failures=0, backups=1, currentFrozenSeconds=5, totalFrozenSeconds=30, frozenSeconds=30`；冻结总时长=第一次25秒+第二次当前5秒，备份成功计数保持1 |
| 16:44:56 → 57 | RCON `stop` | 控制器 `World resumed after 5 seconds.`、`Stopping. Freezes=2, failures=0, backups=1.`；Minecraft `Stopping server`、全部维度保存；Gradle `BUILD SUCCESSFUL in 1m 23s`，后台任务 exit 0，25575/25576 无监听；**T11 + 优雅停服通过** |

> 日志检索注意：配置命令文本被控制器引用日志记录一次，真实 `[Server] [IdleBackup] marker-fired-after-freeze` 输出仅一次；`Idle backup command ... executed` 日志恰为一次。第二次冻结没有第二份执行日志或服务端标记。

### 1.2.1 相关自动化覆盖（8 项新增：7 个控制器测试 + 1 个版本守卫；另有 2 个既有测试更新断言，其余 21 个既有测试不变通过）

| 测试 | 覆盖的行为 | 结果 |
|---|---|---|
| `idleBackupIsOptInAndDoesNotRunForOrdinaryFreeze` | 默认关闭时普通冻结不派发命令，`backups=0` | 通过 |
| `idleBackupRunsAfterTheWorldIsFrozenAndIsReportedInStatus` | 成功后执行、执行时已冻结、`backups=1` 与 status 字段 | 通过 |
| `backupRunsAfterPreFreezeSaveAndFreezeTransition` | 开启保存时先 `saveEverything`→冻结→备份，命令看到 `frozen=true` | 通过 |
| `idleBackupCooldownSkipsEarlyFreezeAndAllowsTheExactBoundary` | 首次成功 t0；t1 冷却内跳过；t60 精确边界再次执行 | 通过 |
| `zeroBackupCooldownAllowsBackupAfterEverySuccessfulFreeze` | cooldown=0 每次成功冻结都可执行 | 通过 |
| `blankOrNullBackupCommandIsSafelySkipped` | null、空串、空白均不执行，不增加 backups/failures | 通过 |
| `backupFailureKeepsFreezeIntactIsNotCountedAndRetriesAtNextFreeze` | 命令抛 RuntimeException：保持 AUTO_FROZEN/所有权；failures 不增、backups 不增；不循环重试；下次冻结可重试（不被上一次失败冷却锁住） | 通过 |
| `recentJoinAndLeaveDoNotCauseAnInstantFreezeAtZeroDelay` / `recentLeaveIsGuardedSeparatelyFromOlderJoinActivity`（更新断言） | 1 秒保护窗报 ACTIVE，窗口结束才进入倒计时/零延迟冻结 | 通过 |
| `BuildInfoTest.generatedVersionMatchesTheGradleProjectVersion` | 生成版本与 Gradle project.version 一致 | 通过 |

### 1.2.1 发布时快照与晚间补测更新

- **发布事实**：已创建并合并 PR #4、三次远端工作流均成功、annotated tag 与 Release 已发布，GitHub API `releases/latest` 为 `v1.2.1`；主 README、CHANGELOG、TEST_PLAN、六语言页面与 Pages 线上同步。回滚点：上一稳定 Release `v1.2.0` 仍在，PR #4 前一 main 为 `ccaa01a`。
- **晚间补测已覆盖**（详见下方专项记录）：官方 Release 主 Jar 已独立装入全新 NeoForge 21.1.268 专用服务端并实跑；真实 Simple Backups `1.21-4.0.30` 已由 V1.2.1 冻结钩子自动触发、完成归档并手动恢复启动；损坏 TOML 启动由 NeoForge 自动备份并重建默认配置；锁定 `level.dat` 成功注入真实存档 I/O 错误。以下历史边界保留，并标明哪些已被补测更新。
- **当时未安装、晚间已安装第三方备份模组**：`say` 验证通用派发；晚间又用 Simple Backups 验证真实创建命令、归档完成与恢复。但该验证只针对此模组此版本，不代表任意备份模组；`backups` 仍只是“控制器认为已派发”的次数，不等于第三方完成或可恢复。晚间还发现**未知/不完整命令只写控制台错误、不抛异常，仍会被计入 backups 并消耗冷却**，详见专项记录与后续建议。
- **当时未做、晚间已部分完成真实 I/O 故障**：锁定 `level.dat` 使原版保存出现 10 次重命名失败并 `aborting, progress might be lost`；控制器仍冻结且未进入 failure/retry。原因见专项记录。这不等同于真实磁盘写满、硬件损坏或异步写入故障。
- **仍未做**：真实客户端登录/多玩家并发（T2/T4c/T10/T14）、真实磁盘满/硬件故障、崩溃恢复、大型整合包 200+ 或生产服长时间运行（T13）、对其他第三方备份模组的兼容矩阵；`save-all` 只是原版保存命令，不提供独立备份版本管理/恢复保证。
- 后续应保留的改进：① 在执行前用 Brigadier 解析或捕获命令失败回执，避免把未知命令计为成功；② 若备份模组命令异步，考虑可配置的“备份完成回执”集成；③ 评估读取 `saveEverything` 更细的失败状态或在实际失败时发出显式风险警告。1.2.1 不具备这些保证，当前发布产物不冒充已修复。

### 发布后专项实测记录（2026-12-25 21:06–21:13 HKT）

测试目录均为 `work/` 下隔离副本，不进入仓库或发布附件。原始日志保留于本机 `work/v121-*.log`。全程未使用或连接任何第三方在线服务玩家账号，未发送私人世界数据到外部备份服务。

| 专项 | 操作与环境 | 实际结果 | 判定/限制 |
|---|---|---|---|
| 官方 Release Jar 独立安装 | 用 NeoForge `21.1.268` installer 新装 `work/standalone-server-v121-official`，仅把官方附件 `serverstasis-1.2.1.jar` 放入 `mods/`；隔离世界、JDK 21、本机 RCON | 安装后 Jar SHA-256=`56b481…e55b5a` 与 Release 一致。21:06:49 ModDiscoverer `Found mod file "serverstasis-1.2.1.jar"`；21:06:56 `Server Stasis 1.2.1 initialized.`；21:07:03 Done/RCON/Controller started；21:07:13 空服自动冻结 `freezes=1`，真实服务端 `say` 标记出现且 `backups=1`；21:07:18 status `AUTO_FROZEN, frozen=true, ownsFreeze=true, freezes=1, failures=0, backups=1, currentFrozenSeconds=5`；RCON stop 保存退出，exit0，0 ERROR/FATAL、0 端口残留 | **通过**。这是成品附件在真正独立 NeoForge 安装中的加载/运行证据，不再只是 ModDev类路径。日志：`v121-standalone-runserver.log`、`v121-standalone-rcon.log` |
| 真实备份模组安装与选型 | Modrinth 查询 `simple-backups`（project id `fzSKSXVK`）；选 Simple Backups `1.21-4.0.30`，NeoForge `>=21.1.115`、MC `>=1.21.1`、Apache-2.0；jar 70,269字节、SHA-512 匹配 Modrinth `a1a995…dc9`（SHA-256 `0c3227…29ec`）。与官方 V1.2.1 同放独立服务器 `mods/` | 21:07:44 同时发现两模组；21:07:56 RCON/Done；`/help simplebackups` 显示实际命令为 `/simplebackups backup (start\|pause\|unpause)` 与 `/simplebackups mergeBackups`。注意不是 `/backup start` | **真实模组加载成功**；命令名依模组而变，配置前应查该版本命令树。Simple Backups 自带文档/命令树未列出恢复命令，本次恢复用标准 ZIP 手动提取。 |
| 负向探针：错误命令/冷却误计 | 首次隔离配置 `backupCommand="backup start"`。21:08:06 冻结后执行 | Minecraft 日志先输出 `Unknown or incomplete command ... backup start<--[HERE]`；控制器却立即输出 `Idle backup command 'backup start' executed. Total backups=1.`；status `backups=1`。之后手动 RCON `/simplebackups backup start` 才实际开始并完成备份 | **发现已发布1.2.1的真实缺陷/限制**：`performPrefixedCommand` 对未知命令只记录失败、不抛 RuntimeException，V1.2.1 因而不计入 failures、误计 backups 并消耗冷却。未改已发布产物；记录为后续补丁首要事项。原始证据：`v121-backupmod-runserver.log`、`v121-backupmod-rcon-probe*.log`、`work/v121-evidence-invalid-command-run/` |
| 正确命令：冻结后自动备份 | 清空该隔离测试世界/归档，将配置改为实测命令 `simplebackups backup start`（`backupOnFreeze=true`、`backupCooldownSeconds=3600`），重启官方 V1.2.1 + Simple Backups | 21:09:35 `World frozen. Total freezes=1.` → 控制器派发 `simplebackups backup start`、`Total backups=1` → SimpleBackups `Backup started...`，21:09:36 `Backup completed in 0.056s (405.0 KB \| 405.0 KB)`。归档 `simplebackups/world/world_2026-12-25_21-09-35.zip`：414,780字节、SHA-256 `18fa66954cf5fd6574d0b56a2aa27d1ed79a51b8c87bbf23951d8b46b9ad6159` | **通过**：真实第三方命令由 Server Stasis 空闲钩子自动触发并完成归档；控制器在派发时计 backups=1，SimpleBackups 约1秒后异步写完成，说明计数不等于完成回执。日志：`v121-backupmod-runserver-correct.log` |
| 冷却下第二次冻结不重复备份 | 21:09:53 status 后 RCON `tick unfreeze`；外部解冻由模组识别并重新倒计时 | 21:09:55 `World resumed after 20 seconds.`、`External unfreeze detected, clearing ownership.`；21:10:00 再次冻结 `Total freezes=2.`；21:10:05 status `freezes=2, failures=0, backups=1`；`simplebackups/world/` 仍仅1个归档，无第二份 `Backup started...`。21:10:15 RCON stop：`Stopping. Freezes=2, failures=0, backups=1.`，保存并 exit0 | **通过**：正确第三方命令在冷却内未重复派发。日志：`v121-backupmod-rcon-correct.log`、`v121-backupmod-rcon-stop2.log` |
| 从真实归档恢复 | `ZipFile.testzip()` 检查归档；在隔离阶段解压仍只接受 `world/` 条目的文件到新目录（14文件、505,519字节；`level.dat` SHA-256 `8d3711…9e3b`、`region/r.-1.0.mca` SHA-256 `8ae3e1…fee2`）；将原 `world` 改名保存，把解压的 `world` 放到服务器目录；恢复启动时临时设 `enabled=false`、`backupOnFreeze=false` 避免新备份干扰 | 归档15条目、CRC全部正常，含 world 14文件及 `backup.log`。重启日志 21:10:44 `Preparing level "world"`、21:10:45 `Preparing start region for dimension minecraft:overworld`、21:10:47 `Done (3.084s)!`、RCON就绪；21:11:03 RCON status `state=DISABLED, enabled=false, frozen=false`、list 0/2；RCON stop 后 exit0、`All dimensions are saved`、0 ERROR/异常 | **通过（手动恢复）**：恢复后的真实世界可被 NeoForge 正常读取并保存；不能证明全量区块/实体完整，也未验证 Simple Backups 的自动恢复（该版本命令树未提供）。日志：`v121-backup-restored-runserver.log`、`v121-backup-restored-rcon.log` |
| 损坏 TOML 启动 | 在新的隔离副本把 `serverstasis-common.toml` 写成解析非法内容（`emptyDelaySeconds = [[[`、未闭合字符串）；启动官方V1.2.1，等待到 Done 并查询 RCON | 21:11:27 NeoForge `ConfigTracker/CONFIG` WARN：`Failed to load config serverstasis-common.toml: ... ParsingException... Attempting to recreate`；保留原损坏内容为 `serverstasis-common-1.toml.bak`（152字节），重写默认配置（delay60/grace120/interval10/debug=false/backupOnFreeze=false）。21:11:32 Done；Controller started；RCON status `ACTIVE, enabled=true, configUnavailable=false, frozen=false`；stop 正常保存 exit0 | **通过（实际行为）**：NeoForge 21.1.268 在配置同步阶段捕获了损坏 TOML 并重建默认值，没有导致启动崩溃；这是加载器恢复，不是控制器热读取失败路径。早期文档“无法拦截启动阶段解析失败”应更新为“此环境观察到加载器自动恢复，默认值生效且原坏文件留档”。日志：`v121-fault-invalid-toml.stdout.log` |
| 真实保存 I/O 错误注入 | 隔离副本配置 `emptyDelaySeconds=12`、`saveBeforeFreeze=true`、`debug=true`；21:12:30 用另一进程以 Windows `FileShare.Read` 持有 `world/level.dat`（禁止服务器改名/删除/写入），持续到21:13:25；控制器 21:12:46 进入未保存先冻结流程 | 21:12:46 原版 `Util` 连续10次 ERROR `Failed to create backup .\\world\\level.dat_old, retrying k/10` / `Failed to rename ... 另一个程序正在使用此文件`，最终 `aborting, progress might be lost`；随后 `ThreadedAnvilChunkStorage: All dimensions are saved`、控制器直接 `World frozen. Total freezes=1.`。期间/之后 status `AUTO_FROZEN, frozen=true, ownsFreeze=true, freezes=1, failures=0, backups=0`。锁于21:13:25释放后 RCON stop，21:13:39保存成功退出，`level.dat` 更新且 `level.dat_old` 存在，0失败计数 | **部分通过/重要限制**：真实保存错误没有阻止冻结、未崩溃，锁释放后停服写盘恢复；但 `MinecraftServer.saveEverything` 在该场景没有向控制器体现失败（无 `Pre-freeze save reported failure` 警告），因此实际 I/O 错误可能被原版吞掉并显示“All dimensions saved”。单测只保证伪主机返回 false/抛异常时继续冻结并告警，不能保证真实底层可靠上报。玩家数据/磁盘健康必须依赖独立备份与监控。日志：`v121-fault-save-locked.log`、`v121-lock-held.txt` |

**补测结论**：上述四项可安全本地复现的验证已完成并留存原始日志；同时找到两项需要在后续版本处理的真实限制（错误命令误计成功、原版保存错误可能被吞）。除非另开补丁版本并完成构建/CI/发布，本记录不改变已发布 V1.2.1 的二进制或其公开版本状态。真实客户端、多玩家、真实磁盘写满/硬件损坏与大型整合包仍是未验证边界。

---

## 1.2.0 历史验证快照（2026-12-24）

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
