# 软件构造实践 2026秋 · 工作区

哈工大（深圳）《软件构造实践》课程工作区：课程材料 + 笔记站 + 小组 Android 项目（迁移 Windows 端程序 + 网络功能）。

**仓库**：https://github.com/Lin23-071/SoftProject-AirCombat-2611 （私有） · **成员**：Q / 卷

## 目录结构

```text
软件构造2026/
├── 原始素材/            # 课程原始材料（只读，按实验分目录；清单见笔记站「原始素材索引」）
│   ├── 实验一/          # 实验1.pdf / 实验1-旧版.pdf
│   ├── 实验二/          # 实验2.pdf / SurfaceViewDemo.zip
│   ├── 实验三/          # 实验3.pdf / 实验3-旧版.pdf / Actvity_SoundPool*.zip / HandlerDemo*.zip,rar
│   └── 实验四/          # 实验4.pdf / SQLiteDemo.zip
├── notes/               # 笔记站（本仓库的核心）
│   ├── md/              # ★ 笔记事实源，所有内容写这里
│   ├── assets/          # 站点样式壳（shell.html / site.css / app.js）
│   ├── build.mjs        # 零依赖生成器
│   └── site/index.html  # 构建产物（单文件，双击可看）
├── windows-original/    # Windows 端原版代码（Q 的 AircraftWar，只读迁移基线）
│   └── AircraftWar/
└── README.md
```

## 常用操作

```bash
# 改完笔记后重建站点
node notes/build.mjs

# 双击打开（或用浏览器打开 notes/site/index.html）
```

## 写作约定（详见站内「协同工作流与作者标注」页）

- md 是唯一事实源，`site/index.html` 是产物，不要手改。
- 文件名 `数字-标题.md` 控制排序，不要带冒号。
- 站内互链 `[[页面名]]`；提示块 `> [!NOTE|BASIS|WARN|TODO|WHY]`；待办 `- [ ]` 自动聚合到进度看板。
- 讨论时标名：`> [!FROM @你的名字]`（颜色按名字固定分配）。
- 内容作者归属以 git 提交记录为准，正文不做全文分色。

## 协作流程

1. 改动前 `git pull --rebase`；提交信息格式 `类型: 摘要`（note/doc/chore）。
2. 新实验材料（PDF / 附件包）从 GeniusTA 下载，按实验放 `原始素材/实验N/`，并新建对应 `实验N-*` 笔记页。
3. 本仓库为**私有**仓库，课程代码不对外公开。
