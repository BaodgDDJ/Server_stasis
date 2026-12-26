# Server Stasis 多语言项目主页

这是 Server Stasis 的静态品牌与项目介绍站，面向玩家、服主、开发者和译者。设计语言从模组图标延伸而来：深海蓝夜色、冰晶青高光、磨砂玻璃面板，以及一台会响应你操作的“世界监视器”。

**线上地址：** <https://baodgddj.github.io/Server_stasis/>

## 当前支持的语言

| 代码 | 语言 | 页面 |
|---|---|---|
| `en` | English | 站点根路径 `/`（默认语言，也是无 JavaScript 时的回退） |
| `zh-CN` | 简体中文 | `/zh-CN/` |
| `zh-TW` | 繁體中文 | `/zh-TW/` |
| `ja` | 日本語 | `/ja/` |
| `ko` | 한국어 | `/ko/` |
| `es` | Español | `/es/` |

首次访问英文根路径且尚未手动选择语言时，页面会依据浏览器语言自动跳转到对应翻译；通过右上角地球菜单做出的选择会记在 `localStorage`。没有 Cookie、没有跟踪器、没有外部字体或 CDN 依赖。

## 页面里有什么

- **Hero**：冰封服务器主视觉、产品定位、主下载按钮（V1.2.2）、34 项单测 / 双平台 CI / 0 客户端安装 / MIT 四个数据点，以及会显示 `AUTO_FROZEN` 的世界监视器。
- **Features**：六项核心特性——空服自动冻结、登录瞬醒、仅服务端、管理员控制权、`/stasis status` 可观测性、TOML 调校，附一个只读配置预览。
- **How it works + 交互式状态机游乐场**：四个阶段说明，包括 V1.2 主线成功冻结后受冷却约束的可选备份命令；真实可点的本地模拟演示。点击“最后一名玩家离开”会进入琥珀色 `COUNTDOWN`，五秒进度环结束后切到冰蓝 `AUTO_FROZEN` 并累计冻结时长；玩家加入会恢复 `ACTIVE`、写入恢复日志；重置后可重复测试，冻结计数会递增。演示是纯前端模拟，不连接任何服务器，也不执行真实备份命令。
- **Quick start**：下载校验、放进 `mods/`、启动服务器三步。
- **Versions**：V1.2.2（可靠性修复 · NeoForge 21.1.268 / Minecraft `[1.21.1,1.22)`：空闲备份只在命令回调确认接受时计数，冻结前探测存档目标并以 `saveWarnings` 提示风险）与 V1.1.0 Stability Edition（维护线 · NeoForge 21.1.194 / Minecraft `[1.21.1]`）的对比、下载、校验和、发布说明与维护策略。
- **Quality / Evidence**：34 个确定性单测（V1.2 主线；V1.1.0 维护线保持 23 个）、Ubuntu + Windows 构建、`verifyJar`（含生成的 `BuildInfo`）、校验和、真实无头 NeoForge 专用服务端冒烟，以及明确列出的未实测边界与人工测试计划链接。V1.2.1/1.2.2 发布后实测完成官方 Jar 独立安装、Simple Backups 真实创建/恢复与锁文件 I/O 注入；不同第三方备份完成保证、`saveWarnings` 不能保证存档完整等边界均已公开说明。
- **Community**：参与代码、翻译与实测报告的入口。

无障碍与性能：语义化地标、跳至正文链接、键盘可操作的原生 `<details>` 语言菜单、可见焦点环、`aria-live` 状态反馈、图片替代文本、`prefers-reduced-motion` 下关闭粒子与位移动画。主图使用 WebP（约 27 KB / 96 KB），社交分享图 `og-cover.png` 为 1200×630，运行时零第三方请求。

## 目录结构

```text
site/
├── _template.html          # 唯一的页面模板（包含所有结构与本地化占位符）
├── _build.py               # Python 标准库静态生成器；--check 仅校验是否同步
├── assets/
│   ├── styles.css          # 视觉系统、交互状态样式、响应式与 reduced-motion
│   ├── app.js              # 语言记忆/检测、移动菜单、滚动揭示、Canvas 冰尘、状态机演示
│   ├── logo-512.webp       # 主图优化派生版本
│   ├── logo-1024.webp
│   ├── favicon.png
│   └── og-cover.png        # 1200×630 社交分享预览
├── i18n/                   # 6 × 162 条字符串的纯 JSON 字典
├── index.html              # 生成的英文根页面（勿手改）
├── zh-CN/index.html        # 生成的本地化页面（勿手改）
├── zh-TW/index.html
├── ja/index.html
├── ko/index.html
└── es/index.html
```

所有页面都由同一模板与对应字典生成；生成后的 HTML **已提交到仓库**，所以 GitHub Pages 不需要在服务器端运行 Python 或 Node。

## 本地预览与构建

仅需 Python 3（生成器只用标准库）：

```bash
# 1. 重新生成六种语言页面
python site/_build.py

# 2. 校验已提交页面与模板/字典同步（CI 使用同一命令）
python site/_build.py --check

# 3. 本地预览
python -m http.server 8765 --bind 127.0.0.1 --directory site
# 在浏览器打开 http://127.0.0.1:8765/
```

页面是纯静态文件，也可以直接打开英文 `site/index.html`；自动语言跳转使用相对路径，建议通过 HTTP 服务预览以覆盖全部功能。

## 如何新增或修改一种语言

1. 复制 `site/i18n/en.json` 为目标语言字典（例如 `site/i18n/fr.json`），保持扁平键、`{seconds}` / `{count}` 占位符以及 `<code>` 标签逐键一致。
2. 在 `site/_build.py` 的 `LOCALES` 注册：输出路径、语言自称、BCP-47 `lang`、Open Graph locale。生成器自动产出语言菜单、`hreflang` 与 `og:locale:alternate`。
3. 运行 `python site/_build.py`，提交新字典与生成页面；`--check` 会阻止漏译、错键或忘记重建。
4. 如果该语言需要特别的字体/断行规则，在 `styles.css` 末尾的 *Localized typography tuning* 区域添加 `html[lang="…"]` 规则，并做桌面 + 手机的截图回归。

翻译风格：标题短促有力、正文自然，不逐字硬译；保留产品名、命令、配置键、状态枚举、版本范围和文件名等字面值。技术声明不得比原文更强——例如“已在真实专用服务端验证”不能写成“通过了所有真实客户端验证”。

## 设计与交互约定

- 色彩：背景 `#040d19` / `#030a13`；冰青 `#7ce7ff`；运行绿 `#69f0c5`；倒计时琥珀 `#ffc56d`；唯一暖色警示用于“未实测边界”卡片。
- 字体：全部使用系统字体栈（拉丁为 Segoe UI / system-ui，CJK 覆盖苹方、微软雅黑、日文与韩文字体），避免第三方字体请求；代码与数据使用 Cascadia Code / Consolas 等宽字体。
- 演示状态颜色：`ACTIVE` 绿色、`COUNTDOWN` 琥珀、`AUTO_FROZEN` 冰蓝；颜色与状态文字同时变化，不只依赖颜色。演示计时固定为 5 秒且明确标注为本地模拟。
- 文案/数据修改后请同时验证：桌面 1440、平板约 820、手机 390 与 320 宽度无横向滚动；六种语言均能切换并记忆；演示按钮、重置、错误日志计数、reduced-motion 与键盘焦点可用。

## 部署

[`.github/workflows/pages.yml`](../.github/workflows/pages.yml) 在 `main` 的 `site/**` 发生变化时：

1. 在 Ubuntu 上运行 `python3 site/_build.py --check` 做生成物同步门禁；
2. 使用官方 `configure-pages`、`upload-pages-artifact`、`deploy-pages` 将 `site/` 发布到 GitHub Pages；
3. PR 只跑校验，不部署；合并且校验通过后才更新线上页面。

仓库 Settings → Pages 的 Source 应设为 **GitHub Actions**。站点无需构建依赖、无需密钥、无需服务端。

## 许可与署名

页面内插画来自项目原始 `src/main/resources/serverstasis/logo.png`，经 WebP 压缩与圆角裁切派生素材；原始素材未改动。Server Stasis 原创作者 Hrodebert81，项目维护 BaodgDDJ 与贡献者，MIT License。Minecraft 是 Mojang Studios 的商标，本项目并非 Mojang 官方产品。
