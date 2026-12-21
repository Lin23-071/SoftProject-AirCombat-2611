---
title: 实验四五Android实现梳理
group: 结项验收
updated: 2026-12-21
tags: [结项验收, 讲解, Android, 函数, 调用链]
---

# 实验四 / 五 Android 端实现梳理

> [!BASIS]
> 全部依据 `main`（`ebea6eb`）下 `project/AircraftWar2026/app/src/main/java/`、`app/src/test/java/`、`app/src/androidTest/java/` 与两份 Manifest。下表路径统一省略前缀 `app/src/main/java/edu/hitsz/`；行号可用于现场定位。总览见 [[结项验收讲解总览]]。

> [!WHY]
> 讲解时把 Android 端讲成**三层**：数据层（实验四，同一接口两种实现）、协议层（`network/`，纯 Java 可单测）、页面层（`online/` / `cloud/` / `ranking/`，只做状态与展示）。网络线程不碰游戏可变集合，游戏线程不碰 Socket，靠 `MySurfaceView` 的快照回调衔接——这是最容易被老师问到的架构点。

## 1. 实验四：成绩模型与 DAO

| 类（路径） | 关键方法 | 职责 / 行为 |
|------------|----------|-------------|
| `dao/PlayerScore.java:17` | 构造 `(recordId, playerName, score, difficulty, playedAt)`:29 / `(playerName, score, difficulty)`:54、`compareTo`:97、`getDate`:85 | 五字段全 `final`；校验 ID/姓名非空、分数非负、难度三档、时间非负；`getDate()` 由 `playedAt` 格式化而非另存字符串；**排序 `score DESC → playedAt ASC → recordId ASC`** |
| `dao/ScoreDao.java:13` | `addScore`:21、`getAllScores`:30、`deleteScore`:37 | 统一接口：同 ID 不新增、返回已排序非 null 列表、读失败不伪装空榜、按 `recordId` 删除 |
| `aircraftwar2026/data/ScoreJsonCodec.java:17` | `encode`:23、`decode`:44、内部 `Parser`:107 | 纯 Java JSON，不依赖 Android / Gson；转义与 `\uXXXX`、严格类型校验、拒绝尾随内容 |
| `aircraftwar2026/data/FileScoreDao.java:22` | 三个 `synchronized` DAO 方法:34/49/60、`readAll`:68、`writeAll`:80 | 私有 `scores.json`，按 `recordId` 幂等；`IOException` 抛 `UncheckedIOException`；父目录自动创建 |
| `aircraftwar2026/data/RankDbHelper.java:14` | `onCreate`:42、`onUpgrade`:48 | `rank.db` / `scores` / v1，`record_id TEXT PRIMARY KEY`；**`ORDER_BY` = `score DESC, played_at ASC, record_id ASC`**:33；升级不删表 |
| `aircraftwar2026/data/SQLiteScoreDao.java:21` | `addScore`:33、`getAllScores`:50、`deleteScore`:76、`exists`:84 | `insertWithOnConflict(..., CONFLICT_IGNORE)` 幂等；`db.query` 参数化 `difficulty=?` + `ORDER_BY`；`try(Cursor)` 关游标 |
| `aircraftwar2026/data/RankingStoreAdapter.java:20` | `getAllScores`:32、`addScore`:51、`deleteScore`:64 | `RankRecord ↔ PlayerScore` 五字段互转，异常上抛不吞成空榜；UI 端口与数据层唯一接缝 |
| `aircraftwar2026/data/ScoreDaoFactory.java:16` | `create(Context)`:24、`createFileDao(Context)`:31 | **唯一切换/注册点**：正式返回 `SQLiteScoreDao`，`createFileDao` 保留文件版对照 |
| `AircraftWarApplication.java:19` | `onCreate`:23 | 用 Application Context 建 DAO → `new RankingStoreAdapter` → `RankingStores.installFactory(...)`；主清单 `android:name=".AircraftWarApplication"` |
| `ranking/RankingStores.java:7` | `open`:17、`installFactory`:21、`resetFactory`:26 | 默认 `UNAVAILABLE` 抛 "Ranking storage has not been connected"，接线前页面读写会失败（实验四的已知过程状态） |
| `ranking/RankRecord.java:7` | `ORDER`:8、构造:17 | UI 不可变快照，`ORDER` 与 `PlayerScore.compareTo`、SQLite `ORDER_BY` 三处一致 |

## 2. 实验四：页面与状态

| 类 | 关键方法 | 讲解要点 |
|----|----------|----------|
| `ranking/ScoreEntryViewModel.java:17` | `initialize`:33、`save`:42、`notifyChanged`:71 | 单线程 executor + 主线程 Handler；只初始化一次、`UUID` 生成 `recordId`；后台 `RankingStores.open(...).addScore`，异常记日志不假报成功；**保存成功后**才 `CloudUploads.uploadIfEnabled`（云失败不影响本地 `saved`） |
| `ranking/RankingActivity.java:35` | `loadRanks`:109、`confirmDelete`:142、`deleteRecord`:155、内部类 `UploadActions`:185 等 | `generation` 防旧结果覆盖；按难度二次过滤；`null` 显示失败 + 重试；`UploadActions` 依 `CloudUploadTracker.State` 决定按钮 |
| `ranking/RankAdapter.java:19` | `replaceRecords`:48、`getView`:63 | `BaseAdapter` + Holder 复用、每行重绑、第一名高亮；端口为 null 时不显示删除/上传区（云榜只读） |
| `ranking/RankingStore.java:7` | 三方法 | UI 数据端口，契约注明「后台调用，异常表示失败」 |

## 3. 实验五客户端：`network/`（协议层，纯 Java 可单测）

| 类 | 关键方法 / 常量 | 职责 / 行为 |
|----|-----------------|-------------|
| `network/SocketClient.java:20` | `connect(host,port,Listener)`:65、`close`:135、`send`:161 | 后台线程建连、**5 秒超时**:84；UTF-8 `BufferedWriter` 写 `newLine` + `flush`，`BufferedReader.readLine()` 逐行；单线程 `sendExecutor` 串行发；拒绝含 `\n` 的消息；写失败 `onFailure` + `close`；`finally close()` |
| `network/LobbyRequests.java:10` | `ping`:16、`createRoom`:21、`joinRoom`:28、`ready`:39、`score`:49、`encode`:73 | 统一 `type + UUID request_id + payload`；`ready` 顶层 `room_code`；`score` 按 `ended` 选 `GAME_OVER`/`SCORE` 与 `final_score`/`score`，顶层带 `match_id`、`seq` |
| `network/LobbyMessages.java:12` | `readStart`:18、`readRoomState`:42、`requiredText`:68 | START 要求 `player_ids` 恰 2；ROOM_STATE 要求 `members` 1..2、`ready` 为 Boolean；非空字符串严格校验 |
| `network/MatchMessages.java:11` | `readOpponent`:33、`readResult`:42、`nonnegativeInteger`:72 | RESULT 要求 `scores` 恰 2、`winner_id` 为 String 或 `JSONObject.NULL`；整数只接受 `Integer/Long` 且非负 |
| `network/MatchStart.java` / `RoomState.java` / `MatchResult.java` | 各自构造器 | 校验双方身份、成员数、平局 `winnerId==null`、非平局胜者等于最高分者；集合拷为只读 |
| `network/CloudEndpoint.java:9` | `parse`:16、`uploadUrl`:35、`listUrl`:38 | 只收 origin（http/https），拒 userInfo/query/fragment/非空 path；路径固定 `/api/ranks` |
| `network/CloudRankClient.java:18` | `list`:35、`upload`:41、`execute`:54 | 共享 `OkHttpClient`（连接 5s / 读 10s / 写 10s / call 15s，禁重定向）；`peekBody(1_048_577)` 限 1 MiB；**201 期待时允许 200（同 ID 重传）** |
| `network/CloudRankCodec.java:18` | `encodeRecord`:23、`checkUploadReply`:34、`decodeRanks`:44、`integer`:89 | 显式下划线字段；上传确认要求 `ok=true` 且 `record_id` 匹配；查榜校验难度一致、≤20 条、无重复 ID 与串难度，整数文本须匹配 `0|[1-9][0-9]*` |
| `network/CloudUploadTracker.java:8` | `State` 枚举、`begin`:31、`complete`:42 | `origin + "\n" + recordId` 为键，递增 token 防旧响应覆盖新状态 |
| `network/HeartbeatMonitor.java:9` | **`INTERVAL_MILLIS=5_000`、`TIMEOUT_MILLIS=15_000`**、`recordPing`:37、`recordPong`:54、`isTimedOut`:63 | 最多 3 个待确认 PING，只认匹配且未过期的编号；调用方传单调时钟 |

## 4. 实验五客户端：`online/`（大厅 / 对局 / 结果）

| 类 | 关键方法 | 讲解要点 |
|----|----------|----------|
| `online/LobbySession.java:8` | `startMatch`:56、`canReady`:81、`applyRoomState`:103、`acceptsAbort`:47、`rejectRequest`:124 | 主线程持有的纯 Java 状态；首份房间快照必须匹配建房/入房 `request_id`，后续快照必须同房间/同身份/同难度；**`canReady()` 要求 `members.size()==2`**（联调修复点） |
| `online/OnlineMatchState.java:8` | `recordLocal`:52、`recordOpponent`:65、`acceptResult`:79、`abort`:98 | `SCORE` 与 `GAME_OVER` 共用 `++localSeq`；拒绝负分/中断/分数倒退/过期 seq；RESULT 可权威确认对手结束；本地已结束后停本地更新但仍收对手消息 |
| `online/OnlineLobbyActivity.java:28`（652 行，核心） | `connectToServer`:325、`sendTrackedRequest`:172、`handleServerMessage`:399、`showOnlineGame`:488、`publishLocalState`:499、`openAcceptedResult`:518、`startHeartbeat`:568、`endConnection`:543/548 | **同一 Activity 持有同一 Socket**，切到联机局只换 XML；`request_id` 登记 + **8 秒未确认**判定房间超时；收报按 `type` 分发（PONG/START/OPPONENT_*/RESULT/ROOM_STATE/ABORT/ERROR），`JSONException` 提示无效报文；每秒 tick 用 `SystemClock.elapsedRealtime()` 驱动 5s PING / 15s 超时；`onPause` 按中断处理 |
| `online/OnlineGameScreen.java:19` | 构造:39、`renderMatch`:80、`interrupt`:134、`close`:152 | 安装 `MySurfaceView.OnGameStateListener`，`(score, gameOver)` 快照经 `handler.post` 回主线程；`music.release()` 幂等清理 |
| `online/OnlineResultActivity.java:29` | `createIntent`:37、`onCreate`:51、`openRankingIfSaved`:138 | 用 `new MatchResult(...)` 复验 Intent 参数；**`recordId = UUID.nameUUIDFromBytes(matchId + selfId)`** 稳定防重；标题按平局/胜/负；本地保存成功后跳 `RankingActivity` |
| `MySurfaceView.java` | `OnGameStateListener`:61、`setOnGameStateListener`:66、游戏循环:207-212 | `synchronized(stateLock)`；仅在分数或结束标志变化时回调快照，**不跨线程共享敌机/子弹集合** |

## 5. 云榜页面与配置

| 类 / 文件 | 关键方法 | 讲解要点 |
|-----------|----------|----------|
| `cloud/CloudSettings.java:8` | `DEFAULT_ORIGIN="http://10.0.2.2:8080"`、`endpoint`:17、`automatic`:22、`save`:26 | `SharedPreferences` 存地址与自动上传开关（默认关） |
| `cloud/CloudUploads.java:17` | `uploadIfEnabled`:39、`upload`:44、`complete`:58、`changed`:71 | 应用级单例；`CloudUploadTracker.begin` 去重，回调经 `main.post` 校验 token 后改状态、LiveData 刷新按钮 |
| `cloud/CloudRankActivity.java:30` | `loadRanks`:89、`QueryClickListener`:130 | `generation` + `loading.cancel()` 隔离快速切难度的旧响应；失败显示重试**不当空榜**；`new RankAdapter(this, null)` 只读 |
| `DifficultyActivity.java:14` | `DifficultyClickListener.onClick`:34、`startGame`:65 | 三难度进 `MainActivity`；`button_online` / `button_cloud_ranking` / `button_ranking` 分派到三个页面 |
| `MainActivity.java:23` | `gameHandler.handleMessage`:40、`showGameOverIfReady`:113 | 单机结束弹录名 → 同一 `ScoreEntryViewModel` → 同一 DAO，联机结果页也复用这条保存流程 |
| `app/src/debug/AndroidManifest.xml:6` | — | `<application android:usesCleartextTraffic="true" />`，**仅 Debug** 允许本机/局域网 HTTP 调试，Release 不继承；主清单只加 `INTERNET` 权限并注册 `.AircraftWarApplication` |

## 6. 调用链（现场可照着指代码）

```text
DifficultyActivity → OnlineLobbyActivity.checkConnectionInput → connectToServer
  → SocketClient.connect(5s) → onConnected → LobbySession.connect + startHeartbeat
  → LobbyRequests.createRoom/joinRoom → sendTrackedRequest(8s 超时) → SocketClient.send
  ← ROOM_STATE → LobbyMessages.readRoomState → LobbySession.applyRoomState → renderLobby
  → LobbyRequests.ready(顶层 room_code) → 服务端双方 READY → START → showOnlineGame
  → MySurfaceView 快照 → OnlineGameScreen → publishLocalState
  → OnlineMatchState.recordLocal → LobbyRequests.score → SCORE / GAME_OVER
  ← OPPONENT_SCORE / OPPONENT_OVER → MatchMessages.readOpponent → renderMatch
  ← RESULT → readResult → acceptResult → openAcceptedResult → OnlineResultActivity
  → ScoreEntryViewModel.save → RankingStoreAdapter → SQLiteScoreDao(rank.db)
  → CloudUploads.uploadIfEnabled → CloudRankClient.upload → POST /api/ranks
  ← CloudRankActivity.loadRanks → CloudRankClient.list → GET ?difficulty=...
```

`ABORT`（`acceptsAbort` + `endConnection`）、`ERROR`（`rejectRequest`）、心跳超时与 `onPause` 中断都汇到同一个 `endConnection`，保证连接、心跳、页面状态一起清理。

## 7. 测试分布（讲解用数字）

`app/src/test/java/` 共 **17 个文件 / 128 个 `@Test`**，代表性分布：`LobbySessionTest` 24、`OnlineMatchStateTest` 22、`HeartbeatMonitorTest` 12、`CloudRankCodecTest` 10、`GameRulesRegressionTest` 9、`AudioRouterTest` 7、`GameCoreAudioCueTest` 7、`CloudRankClientTest` 7、`FileScoreDaoTest` 6、`PlayerScoreTest` 5、`CloudEndpointTest` 5、`CloudUploadTrackerTest` 5、`GameCoreTest` 5、`RankingStoreAdapterTest` 3、`ExampleUnitTest` 1。

`app/src/androidTest/java/` 共 9 个文件、**22 个 `@Test`**：`RankingWorkflowTest` 7、`MusicPlaybackTest` 5、`SQLiteScoreDaoTest` 5、`DifficultyNavigationTest` 2、`RankingNavigationTest` 2、`ExampleInstrumentedTest` 1（另 2 个辅助类）。`SQLiteScoreDaoTest` 覆盖排序、同 ID 防重、按 ID 删除、重开 DAO 留存、特殊字符/SQL-like 输入；`RankingWorkflowTest` 覆盖失败重试不伪装空榜、旋转屏不二次写入、旧难度读不覆盖新选择、行复用重置。

## 8. 联调修复到底改了什么（避免讲错归属）

- 客户端网络/联机/云榜代码只有两次提交：`dcd1d0a`（一次性实现全部）与 `787eb11`（联调修复）。
- `787eb11` 在客户端 **Java 侧唯一业务语句改动是 `LobbySession.canReady()` 增加 `room.members.size() == 2`**，以及 `OnlineLobbyActivity.renderLobby()` 单人房显示「等待对手加入」；其余改动是中文注释、Gradle 注释、两处 Manifest 注释与笔记/验收记录。
- 因此 5 秒连接超时、写失败断开、8 秒请求超时、`CloudRankCodec` 严格校验、5s/15s 心跳、Debug 明文配置**都在 `dcd1d0a` 已存在**，是卷按逐轮反馈增量加入并配了心跳 12 项 / 云榜 27 项测试，不是 12-21 那次修复才加的。
- 「慢连接隔离 / 异常断开立即清房」属于**服务端** `SocketOutbox` 与 `MatchServer.serve`，见 [[服务端与联调实现梳理]]；客户端 `SocketClient` 只有单线程 `sendExecutor`，没有隔离队列。

## 9. 三个最值得主动讲的设计点

1. **接口与实现分离**：`ScoreDao`（数据层）与 `RankingStore`（UI 端口）同构，`RankingStoreAdapter` 互转，`AircraftWarApplication` 一处注册；换成文件版只改 `ScoreDaoFactory`，页面不动。
2. **线程边界**：Socket 线程只做读写，`LobbySession` / `OnlineMatchState` 主线程持有且纯 Java，游戏循环只发布 `(score, gameOver)` 快照，不共享敌机/子弹集合。
3. **失败不伪装成功**：DAO 读失败抛异常、云榜失败显示重试、上传确认要 `ok=true` 且 ID 匹配、`generation`/`token` 防旧响应覆盖——这几条贯穿实验四五，也是 128 项单测的主要覆盖方向。
