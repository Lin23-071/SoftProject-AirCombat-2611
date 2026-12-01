# AircraftWar2026 逻辑层迁移说明

> 代码产出：Q（AI 辅助）｜ 实机验收与调优：卷 ｜ 日期：2026-11-24 ｜ 状态：**实验二已完成（2026-11-28 核查，按课件口径结题）**；`assembleDebug` 通过，APK 12.4 MB

> [!NOTE]
> 完成度判定见 [[实验2-任务要求]] 与 [[决策记录]] D-10：课件第 22 页六条必做中的「画得出/动得起/碰得准」已达标，单测 + 模拟器为证；完整对局与真机手感降级为持续打磨，不阻断实验二结题。

> [!NOTE]
> 分工口径：代码由 Q 产出（AI 辅助标 Q），**实机验证、调优、后续接手归卷**（任务书：卷负责 Android 客户端）。详见笔记站 [[分工与里程碑]] 的 M2 二级拆分。

## 包结构

| 包 | 内容 | 平台依赖 |
|----|------|----------|
| `edu.hitsz.basic` | `AbstractFlyingObject`（移动/碰撞）、`GameBounds`（世界边界）、`SpriteSize`（尺寸注册表） | 无（纯 Java） |
| `edu.hitsz.aircraft` | 英雄机、四种敌机、Boss、抽象基类 | 无 |
| `edu.hitsz.bullet` | 子弹基类与两种子弹 | 无 |
| `edu.hitsz.strategy` | 四种射击策略 | 无 |
| `edu.hitsz.factory` | 敌机工厂、道具工厂 | 无 |
| `edu.hitsz.observer` | 道具观察者 | 无 |
| `edu.hitsz.prop` | 六种道具（音频调用已剥离） | 无 |
| `edu.hitsz.dao` | `PlayerScore` | 无 |
| `edu.hitsz.application.GameCore` | 游戏主循环（从 `BaseGame.action()` 拆出） | 无 |
| `edu.hitsz.aircraftwar2026` | `MainActivity` / `MySurfaceView` / `ImageManager` | Android |

## 与原版的对应关系

| 原版（Windows） | 现在（Android） | 改了什么 |
|-----------------|-----------------|----------|
| `Main.WINDOW_WIDTH/HEIGHT` | `GameBounds.WIDTH/HEIGHT` | 静态常量 → 运行时由 `surfaceChanged` 设置 |
| `BufferedImage` 取宽高 | `SpriteSize` 注册表 | 逻辑层不碰 `java.awt`；尺寸由 `ImageManager` 从 Bitmap 注册 |
| `BaseGame extends JPanel` + `paint(Graphics)` | `GameCore.step()` + `MySurfaceView.drawFrame()` | 逻辑与绘制彻底分离 |
| `java.util.Timer` + `repaint()` | SurfaceView 绘制线程 40ms 一次 `step()` + `drawFrame()` | 统一在一个线程，避免 Swing 定时器 |
| `JOptionPane` 存档弹窗 | 暂无（实验四接本地存储） | |
| `AudioManager` | `AudioCue` / `AudioRouter` / `MusicManager` | 实验三已接 MediaPlayer 背景音乐与 SoundPool 音效，游戏逻辑不依赖 Android |
| `HeroController` 鼠标监听 | `MySurfaceView.onTouchEvent` → `GameCore.moveHeroTo()` | DOWN/MOVE 都更新英雄机中心 |

## `GameCore.step()` 流水线（逐项对齐原版 `BaseGame.action()`）

```
updatePowerUp / updateEffects → generateEnemy → generateBoss → shootAction → bulletsMoveAction
→ propsMoveAction → aircraftsMoveAction → crashCheckAction
→ postProcessAction → checkResultAction → updateDifficultyProgression
```

## 实验二验证记录

Medium Phone（Android 15，API 35）模拟器已安装并启动游戏。背景上下拼接滚动，分数显示在左上角。硬件画布绘制；画面和触摸按同一比例换算，图片只在加载时解码。模拟器上将英雄机从底部中央拖至左侧后，飞机跟随移动。切到桌面再返回，游戏线程数依次为 1、0、1。一次命中后的循环耗时约 41 ms，画面帧间隔第 95 百分位约 52 ms，40 ms 帧预算下仍需真机体验确认；触控处理已观察到模拟器拖动跟随，真实手机触感待验。

运行 `:app:testDebugUnitTest` 可复查五项场景：无子弹时撞机、单颗子弹击中重叠敌机只加一次分、出界回收、英雄机边界限制，以及碰撞/计分相关逻辑。以上为自动测试覆盖，不代表完成完整对局验证。完整对局和真实手机验收待后续记录。

## 后续交接

- 当前 Android 逻辑沿用原版游戏规则，但绘制尺寸、运行时节奏和触控映射已适配硬件画布与 Android 输入，实际速度和手感可能与 Windows 原版不同；对照原版时记录差异并确认是否需要调优。
- 实验三已接难度选择、Intent、BGM/子弹/爆炸/拾取/结束音效，以及 Handler 主线程结束弹窗；2026-12-01 卷已确认 Boss 音乐能听见。按最新反馈，普通与困难首个 Boss 统一为 500 血。

## 实验三本轮修复（2026-12-01）

- `BossEnemy.forward()` 根据 GameBounds 与机身宽度折返；不再沿用 PC 端写死的 800 边界。
- `GameCore` 保证炸弹击毁结算一次；英雄机死亡后停止拾取道具，并在结束时清除强化。
- `HeroAircraft.activatePowerUp(strategy, durationMillis)` 取代原 Timer 方法；`updatePowerUp(40)` 和敌机 `updateEffects(40)` 仅在游戏更新时计时。王牌敌机冰冻后隔帧移动，5 秒后恢复；切后台不会消耗游戏效果时间。
- `MainActivity.onPause/onResume` 同时暂停/恢复游戏更新与音频；音乐类跟踪后台、结束和释放状态，SoundPool 首次播放等待加载回调。所有音频操作仍通过主线程 Handler 执行。
- 首轮修复通过构建、28 项单元测试及 8 项 API 35 设备测试，设备覆盖真实 Boss 事件播放、暂停计时、页面和结束弹窗。最新 500 血调整通过构建及 29 项单元测试；卷已确认 Boss 音乐能听见。实验三按四项功能口径完成，500 血的战斗时长留作持续调优。集成分支已合入 main（`be035a0`），卷随后授权将实验三收尾及实验四笔记一起同步 GitHub main。

## 暂未实现（按课件留到后续实验）

- 分数保存与排行榜（实验四）

## 构建环境备忘

- SDK：本机为 `D:\Software\Android_sdk`（每台电脑使用自己的 `local.properties`，不进 git）
- Gradle 9.2.1 wrapper + AGP 9.0.0 + JDK 21 toolchain（首次自动下载）
- 本机命令行需要 socks 代理才能让 Gradle 下载 toolchain：
  `JAVA_TOOL_OPTIONS='-DsocksProxyHost=127.0.0.1 -DsocksProxyPort=1080'`
- 出包：`.\gradlew.bat :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
