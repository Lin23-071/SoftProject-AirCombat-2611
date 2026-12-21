# 独立 Java 对战与云排行榜服务端

本工程与 Android 工程分开运行。需 JDK 21；以下命令均在**仓库根目录的 PowerShell**执行，`java` / `javac` 需指向该 JDK，也可以替换为本机 JDK 的完整路径。

## 编译与检查

```powershell
$sources = @(Get-ChildItem server/AirCombatServer/src -Recurse -Filter *.java | Select-Object -ExpandProperty FullName)
javac -encoding UTF-8 -d _tmp/server-classes $sources
java -cp _tmp/server-classes edu.hitsz.server.SelfTest
```

当前自测预期为 `SELF-TEST OK: 108 checks passed`。

## 准备 SQLite 驱动

依赖不放进源码仓库或 `git archive` 包，首次运行需下载。使用已验证版本：

```powershell
New-Item -ItemType Directory -Force _tmp/m5-libs | Out-Null
curl.exe -fL --output _tmp/m5-libs/sqlite-jdbc-3.49.1.0.jar https://repo.maven.apache.org/maven2/org/xerial/sqlite-jdbc/3.49.1.0/sqlite-jdbc-3.49.1.0.jar
curl.exe -fL --output _tmp/m5-libs/slf4j-api-1.7.36.jar https://repo.maven.apache.org/maven2/org/slf4j/slf4j-api/1.7.36/slf4j-api-1.7.36.jar
```

## 启动正式 SQLite 服务

```powershell
java -cp "_tmp/server-classes;_tmp/m5-libs/*" edu.hitsz.server.ServerMain --tcp-port 8888 --http-port 8081 --store sqlite --data _tmp/m5-sqlite-data
```

模拟器对战填写 `10.0.2.2` / `8888`，云榜填写 `http://10.0.2.2:8081`。看到 `云榜：SQLite(...)` 和“服务已启动”后保持终端运行。8081是本轮联调配置；端口可通过参数更换。Ctrl+C停止，重启留存需继续使用相同 `--data` 目录。数据库为该目录下的 `cloud-ranks.db`，不与手机私有 `rank.db` 混用。

缺少日志实现时的 SLF4J NOP 提示不影响本项目运行。只想检查通信可用 `--store file`，但文件版不作为课程要求的正式数据库验收路径。

详细协议、环境与验收结果见笔记站“实验5-Q的笔记”“实验5-任务要求”和“结项报告与提交”。
