# 软件构造实践 2026秋 · 工作区（已结项归档）

哈工大（深圳）《软件构造实践》课程工作区：课程材料 + 笔记站 + Android 客户端 + 独立 Java 服务端。Windows 端《飞机大战》迁移至 Android，实验四补成绩存储与排行榜，实验五补双人在线对战与云排行榜。**2026-12-23 用户确认最终验收通过，仓库进入留存/归档状态。**

**仓库**：https://github.com/Lin23-071/SoftProject-AirCombat-2611 （私有） · 组长结项仓：https://gitee.com/fanzhi0918/soft-project-air-combat-2611 · **成员**：Q（林巧）/ 卷（范祉媛）

> **先读**：[`notes/md/31-结项归档与重启开发指南.md`](notes/md/31-结项归档与重启开发指南.md)（或直接打开 `notes/site/index.html` 看站内同名页面）——归档快照、证据索引、复现 SOP、已知边界与将来重启开发的入口都在这一页。报告填写稿在 `notes/final-report.json`，服务端启动说明在 `server/AirCombatServer/README.md`。

## 目录结构

```text
SoftCon2026/
├── 原始素材/                    # 课程原始材料（只读，按实验分目录；大小/SHA-256 见站内「原始素材索引」）
├── windows-original/AircraftWar/# Windows Swing 原版，迁移基线，冻结不改
├── project/AircraftWar2026/    # ★ Android 工程（Android Studio 打开这一层）
│   └── app/src/{main,test,androidTest}/
├── server/AirCombatServer/     # ★ 独立 Java 服务端（TCP 对战 + HTTP 云榜 + 服务端 SQLite）
│   ├── README.md               # 编译 / 依赖 / 启动 SOP
│   └── src/edu/hitsz/server/   # 15 个类，含 SelfTest 与 TestClient
├── notes/                      # ★ 笔记站（md 是唯一事实源）
│   ├── md/                     # 26 篇，文件名「数字-标题.md」，不带冒号
│   ├── assets/                 # 样式壳、17 张结项证据图、2 张验收架构图
│   ├── assignment.json         # 任务书提交稿
│   ├── final-report.json       # 13 节结项报告填写稿
│   ├── read-state.json         # 团队已阅基线
│   ├── build.mjs               # 零依赖生成器
│   └── site/index.html         # 构建产物（单文件，双击可看，勿手改）
├── _tmp/                       # 本机临时产物，gitignore，不入库（编译类、JDBC jar、冒烟数据）
├── .gitignore / .gitattributes
└── README.md
```

## 常用操作

```bash
# 笔记站：改 md 后重建，双击 notes/site/index.html 断网可读
node notes/build.mjs

# 服务端：编译 + 108 项自测（JDBC 驱动 jar 不在仓库，见 server/AirCombatServer/README.md）
javac -encoding UTF-8 -d _tmp/server-classes $(find server/AirCombatServer/src -name '*.java')
java -cp _tmp/server-classes edu.hitsz.server.SelfTest

# Android：用 Android Studio 打开 project/AircraftWar2026/，或命令行
cd project/AircraftWar2026 && ./gradlew testDebugUnitTest assembleDebug
```

完整启动命令、端口（TCP 8888 / HTTP 8081）、模拟器地址与三个验收场景 SOP 见归档指南第 4 节与站内「验收现场讲解稿与追问」。

## 写作约定（详见站内「协同工作流与作者标注」页）

- md 是唯一事实源，`site/index.html` 是产物，不要手改；多分支冲突时用 md 重建站点，不要手拼 HTML。
- 文件名 `数字-标题.md` 控制排序，不要带冒号。
- 站内互链 `[[页面名]]`；提示块 `> [!NOTE|BASIS|WARN|TODO|WHY]`；待办 `- [ ]` 自动聚合到进度看板。
- 讨论时标名：`> [!FROM @你的名字]`（颜色按名字固定分配）。
- 内容作者归属以 git 提交记录为准，正文不做全文分色。

## 协作与归档约定

1. 改动前 `git pull --rebase`；提交信息格式 `类型: 摘要`（`feat`/`fix`/`note`/`doc`/`chore`）。
2. 新实验材料（PDF / 附件包）按实验放 `原始素材/实验N/`，在站内「原始素材索引」登记大小与 SHA-256，并新建对应 md 页。
3. 归档锚点：`final-acceptance`（最终验收快照）、`m5-integration`（联调集成基线，即报告 `codeBaseline` `41d7ada`）、`m4-integration`、`windows-baseline`。两个实验五功能分支均已合入 `main`，保留为历史引用；延续 D-13「里程碑打 tag、不开长期分支」。
4. 本地提交、合并、推送是不同操作；**推送 / 删远端分支 / 合并分支均按每次明确授权执行**。GitHub 侧需 `git -c http.proxy="$HTTPS_PROXY"` 覆盖失效的全局 `socks5h://127.0.0.1:1080`，Gitee 走 SSH 不需代理。
5. 本仓库为**私有**仓库，课程代码不对外公开。
