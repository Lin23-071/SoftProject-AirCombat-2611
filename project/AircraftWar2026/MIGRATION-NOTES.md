# AircraftWar2026 逻辑层迁移说明

> 负责人：Q ｜ 日期：2026-11-24 ｜ 状态：`assembleDebug` 通过，APK 12.4 MB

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
| `BaseGame extends JPanel` + `paint(Graphics)` | `GameCore.step()` + `MySurfaceView.draw()` | 逻辑与绘制彻底分离 |
| `java.util.Timer` + `repaint()` | SurfaceView 绘制线程 40ms 一次 `step()` + `draw()` | 统一在一个线程，避免 Swing 定时器 |
| `JOptionPane` 存档弹窗 | 暂无（实验四接本地存储） | |
| `AudioManager` | 暂无（实验三接 MediaPlayer/SoundPool） | 道具里的播放调用已注释移除 |
| `HeroController` 鼠标监听 | `MainActivity.onTouchEvent` → `moveHeroTo()` | DOWN/MOVE 都更新英雄机中心 |

## `GameCore.step()` 流水线（逐项对齐原版 `BaseGame.action()`）

```
generateEnemy → generateBoss → shootAction → bulletsMoveAction
→ propsMoveAction → aircraftsMoveAction → crashCheckAction
→ postProcessAction → checkResultAction → updateDifficultyProgression
```

## 暂未实现（按课件留到后续实验）

- 道具掉落与效果触发（实验三/四）——`props` 列表已保留，`crashCheckAction` 里的掉落逻辑待补
- Boss 背景音乐切换、命中音效（实验三）
- 分数保存与排行榜（实验四）
- 难度选择页（`GameCore("normal")` 目前写死，实验三接 Intent）

## 构建环境备忘

- SDK：`D:\STUDIO`（`local.properties`，不进 git）
- Gradle 9.2.1 wrapper + AGP 9.0.0 + JDK 21 toolchain（首次自动下载）
- 本机命令行需要 socks 代理才能让 Gradle 下载 toolchain：
  `JAVA_TOOL_OPTIONS='-DsocksProxyHost=127.0.0.1 -DsocksProxyPort=1080'`
- 出包：`.\gradlew.bat :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
