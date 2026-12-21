package edu.hitsz.server;

import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/** Zero-dependency Java self-test: run with `java edu.hitsz.server.SelfTest`. */
public final class SelfTest {
    private static int checks;

    private SelfTest() {
    }

    public static void main(String[] args) throws Exception {
        testJson();
        testRankRecord();
        testFileStore();
        testMatchProtocol();
        testProtocolEdges();
        testCloudHttp();
        testCloudHttpServerError();
        System.out.println("SELF-TEST OK: " + checks + " checks passed");
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError("FAILED: " + name);
        }
        checks++;
    }

    private static Map<String, Object> packet(String line) {
        return Json.object(Json.parse(line));
    }

    private static String request(String type, String requestId, Map<String, Object> payload) {
        Map<String, Object> packet = Json.map();
        packet.put("type", type);
        packet.put("request_id", requestId);
        packet.put("payload", payload);
        return Json.write(packet);
    }

    private static String request(String type, String requestId, Map<String, Object> payload,
                                  String topKey, Object topValue) {
        Map<String, Object> packet = Json.object(Json.parse(request(type, requestId, payload)));
        packet.put(topKey, topValue);
        return Json.write(packet);
    }

    private static final class Recorder implements Session.Sink {
        final List<String> lines = new ArrayList<>();

        @Override
        public synchronized void send(String line) {
            lines.add(line);
        }

        @Override
        public void close() {
        }

        synchronized String last() {
            return lines.get(lines.size() - 1);
        }

        synchronized int count(String type) {
            int result = 0;
            for (String line : lines) {
                if (type.equals(packet(line).get("type"))) {
                    result++;
                }
            }
            return result;
        }

        synchronized String ofType(String type) {
            for (int i = lines.size() - 1; i >= 0; i--) {
                if (type.equals(packet(lines.get(i)).get("type"))) {
                    return lines.get(i);
                }
            }
            throw new AssertionError("缺少报文 " + type);
        }
    }

    private static void testJson() {
        String original = "{\"name\":\"林巧, \\\"Q\\\"\\n第二行\",\"score\":980,"
                + "\"ok\":true,\"none\":null,\"arr\":[1,{\"k\":\"v\"}]}";
        Map<String, Object> parsed = Json.object(Json.parse(original));
        check("林巧, \"Q\"\n第二行".equals(parsed.get("name")), "JSON 中文/逗号/引号/换行转义");
        check(Long.valueOf(980).equals(parsed.get("score")), "JSON 整数");
        check(Boolean.TRUE.equals(parsed.get("ok")) && parsed.containsKey("none")
                && parsed.get("none") == null, "JSON 布尔与 null");
        check(parsed.get("arr") instanceof List && ((List<?>) parsed.get("arr")).size() == 2,
                "JSON 数组");
        check("林巧, \"Q\"\n第二行".equals(Json.object(Json.parse(Json.write(parsed))).get("name")),
                "JSON 往返");
        try {
            Json.parse("{\"a\":1,}");
            throw new AssertionError("应拒绝尾随逗号");
        } catch (IllegalArgumentException expected) {
            checks++;
        }
    }

    private static void testRankRecord() {
        RankRecord a = new RankRecord("r1", "林巧", 100, "easy", 1000);
        RankRecord b = new RankRecord("r2", "卷", 100, "easy", 900);
        RankRecord c = new RankRecord("r3", "Q", 200, "easy", 5000);
        List<RankRecord> list = new ArrayList<>(List.of(a, b, c));
        list.sort(null);
        check(list.get(0) == c && list.get(1) == b, "固定排序 score DESC / played_at ASC");
        check(RankRecord.fromMap(a.toMap()).equals(a), "成绩线字段往返");
        try {
            new RankRecord("r4", "x", -1, "easy", 0);
            throw new AssertionError("应拒绝负分");
        } catch (IllegalArgumentException expected) {
            checks++;
        }
        try {
            new RankRecord("r4", "x", 1, "hell", 0);
            throw new AssertionError("应拒绝非法难度");
        } catch (IllegalArgumentException expected) {
            checks++;
        }
    }

    private static void testFileStore() throws Exception {
        Path dir = Files.createTempDirectory("aircombat-ranks-");
        Path file = dir.resolve("cloud-ranks.json");
        FileRankStore first = new FileRankStore(file);
        check(first.insert(new RankRecord("r1", "林巧", 100, "easy", 1000)), "首次入库新增");
        check(!first.insert(new RankRecord("r1", "林巧", 100, "easy", 1000)), "同 ID 重试不新增");
        first.insert(new RankRecord("r2", "卷", 300, "easy", 900));
        first.insert(new RankRecord("r3", "Q", 200, "easy", 800));
        first.insert(new RankRecord("r4", "其他", 999, "hard", 700));
        List<RankRecord> easy = first.list("easy", 20);
        check(easy.size() == 3 && easy.get(0).recordId.equals("r2"), "按难度筛选与降序");
        check(first.list("hard", 20).size() == 1, "难度隔离");
        check(first.list("easy", 2).size() == 2, "前 N 条截断");
        FileRankStore restarted = new FileRankStore(file);
        check(restarted.list("easy", 20).size() == 3, "重启服务端后数据仍在");
    }

    private static void testMatchProtocol() {
        MatchServer server = new MatchServer();
        Recorder ra = new Recorder();
        Recorder rb = new Recorder();
        Session a = new Session(ra);
        Session b = new Session(rb);

        Map<String, Object> createPayload = Json.map();
        createPayload.put("difficulty", "hard");
        server.onLine(a, request("CREATE_ROOM", "req-create", createPayload));
        Map<String, Object> state = packet(ra.last());
        check("ROOM_STATE".equals(state.get("type")), "创建房间回 ROOM_STATE");
        check("req-create".equals(state.get("request_id")), "ROOM_STATE 回显 request_id");
        String roomCode = (String) state.get("room_code");
        String playerA = (String) state.get("player_id");
        check(state.get("payload") instanceof Map, "所有报文必须带 payload");
        Map<String, Object> statePayload = Json.object(state.get("payload"));
        check("hard".equals(statePayload.get("difficulty")), "房间难度");
        check(((List<?>) statePayload.get("members")).size() == 1, "房间成员数");

        Map<String, Object> joinPayload = Json.map();
        joinPayload.put("room_code", roomCode);
        joinPayload.put("difficulty", "hard");
        server.onLine(b, request("JOIN_ROOM", "req-join", joinPayload));
        Map<String, Object> joinState = packet(rb.ofType("ROOM_STATE"));
        check("req-join".equals(joinState.get("request_id")), "加入者收到自己的 request_id 回显");
        String playerB = (String) joinState.get("player_id");
        check(!playerA.equals(playerB), "服务端分配不同 player_id");
        check(((List<?>) Json.object(joinState.get("payload")).get("members")).size() == 2,
                "双方看到两名成员");

        server.onLine(a, request("PING", "req-ping", Json.map()));
        check("req-ping".equals(packet(ra.last()).get("request_id")), "PONG 回显 request_id");
        check("PONG".equals(packet(ra.last()).get("type")) && packet(ra.last()).get("payload") != null,
                "PONG 也带 payload");

        Map<String, Object> wrongJoin = Json.map();
        wrongJoin.put("room_code", roomCode);
        wrongJoin.put("difficulty", "easy");
        server.onLine(b, request("JOIN_ROOM", "req-bad", wrongJoin));
        check("req-bad".equals(packet(rb.last()).get("request_id"))
                && "ERROR".equals(packet(rb.last()).get("type")), "非法请求带 request_id 回 ERROR");
        check(Json.object(packet(rb.last()).get("payload")).containsKey("message"), "ERROR payload.message");

        server.onLine(a, request("READY", "req-ready-a", Json.map(), "room_code", roomCode));
        server.onLine(b, request("READY", "req-ready-b", Json.map(), "room_code", roomCode));
        Map<String, Object> start = packet(ra.ofType("START"));
        String matchId = (String) start.get("match_id");
        check(matchId != null && roomCode.equals(start.get("room_code")), "START 顶层 match_id/room_code");
        Map<String, Object> startPayload = Json.object(start.get("payload"));
        check(((List<?>) startPayload.get("player_ids")).size() == 2
                && "hard".equals(startPayload.get("difficulty")), "START 双方 ID 与难度");
        check(ra.count("START") == 1 && rb.count("START") == 1, "START 只广播一次");

        // seq is a top-level field for SCORE/GAME_OVER
        ra.lines.clear();
        rb.lines.clear();
        server.onLine(a, scorePacket(matchId, "SCORE", 100, 1, "score"));
        Map<String, Object> opponentScore = packet(rb.last());
        check("OPPONENT_SCORE".equals(opponentScore.get("type")), "分数转发 OPPONENT_SCORE");
        check(matchId.equals(opponentScore.get("match_id"))
                && playerA.equals(opponentScore.get("player_id"))
                && Long.valueOf(1).equals(opponentScore.get("seq")), "对手报文身份与 seq");
        check(Long.valueOf(100).equals(Json.object(opponentScore.get("payload")).get("score")),
                "对手分数字段");

        server.onLine(a, scorePacket(matchId, "GAME_OVER", 120, 2, "final_score"));
        check("OPPONENT_OVER".equals(packet(rb.last()).get("type")), "单方结束转发 OPPONENT_OVER");
        check(Long.valueOf(120).equals(Json.object(packet(rb.last()).get("payload")).get("final_score")),
                "OPPONENT_OVER 用 final_score");
        server.onLine(b, scorePacket(matchId, "SCORE", 150, 1, "score"));
        check("OPPONENT_SCORE".equals(packet(ra.last()).get("type")),
                "已结束方仍能看到对手后续得分");
        server.onLine(b, scorePacket(matchId, "GAME_OVER", 150, 2, "final_score"));
        Map<String, Object> result = packet(ra.ofType("RESULT"));
        Map<String, Object> resultPayload = Json.object(result.get("payload"));
        Map<String, Object> scores = Json.object(resultPayload.get("scores"));
        check(scores.size() == 2 && Long.valueOf(120).equals(scores.get(playerA))
                && Long.valueOf(150).equals(scores.get(playerB)), "RESULT 双方最终分");
        check(playerB.equals(resultPayload.get("winner_id")), "胜负方向");
        check(ra.count("RESULT") == 1 && rb.count("RESULT") == 1, "双方结束仅结算一次");
        server.onLine(a, scorePacket(matchId, "GAME_OVER", 999, 3, "final_score"));
        check(ra.count("RESULT") == 1, "重复 GAME_OVER 不二次结算");

        // abort on leave
        Recorder rc = new Recorder();
        Recorder rd = new Recorder();
        Session c = new Session(rc);
        Session d = new Session(rd);
        Map<String, Object> normal = Json.map();
        normal.put("difficulty", "normal");
        server.onLine(c, request("CREATE_ROOM", "rc", normal));
        String room2 = (String) packet(rc.last()).get("room_code");
        Map<String, Object> join2 = Json.map();
        join2.put("room_code", room2);
        join2.put("difficulty", "normal");
        server.onLine(d, request("JOIN_ROOM", "rd", join2));
        server.onLine(c, request("LEAVE", "", Json.map()));
        Map<String, Object> abort = packet(rd.last());
        check("ABORT".equals(abort.get("type")) && room2.equals(abort.get("room_code")),
                "离开后对手收到 ABORT 且带 room_code");
        check(Json.object(abort.get("payload")).containsKey("message"), "ABORT payload.message");

        // draw => winner_id null
        Recorder re = new Recorder();
        Recorder rf = new Recorder();
        Session e = new Session(re);
        Session f = new Session(rf);
        server.onLine(e, request("CREATE_ROOM", "re", normal));
        String room3 = (String) packet(re.last()).get("room_code");
        Map<String, Object> join3 = Json.map();
        join3.put("room_code", room3);
        join3.put("difficulty", "normal");
        server.onLine(f, request("JOIN_ROOM", "rf", join3));
        server.onLine(e, request("READY", "", Json.map(), "room_code", room3));
        server.onLine(f, request("READY", "", Json.map(), "room_code", room3));
        String drawMatch = (String) packet(re.ofType("START")).get("match_id");
        server.onLine(e, scorePacket(drawMatch, "GAME_OVER", 50, 1, "final_score"));
        server.onLine(f, scorePacket(drawMatch, "GAME_OVER", 50, 1, "final_score"));
        Map<String, Object> drawPayload = Json.object(packet(re.ofType("RESULT")).get("payload"));
        check(drawPayload.containsKey("winner_id") && drawPayload.get("winner_id") == null,
                "同分平局 winner_id 为 null");
    }

    private static Map<String, Object> difficulty(String value) {
        Map<String, Object> payload = Json.map();
        payload.put("difficulty", value);
        return payload;
    }

    private static String errorCode(String line) {
        return (String) Json.object(packet(line).get("payload")).get("code");
    }

    private static void testProtocolEdges() throws Exception {
        MatchServer server = new MatchServer();
        Recorder ra = new Recorder();
        Session a = new Session(ra);
        server.onLine(a, "not-json");
        check("ERROR".equals(packet(ra.last()).get("type")) && "BAD_PACKET".equals(errorCode(ra.last())),
                "非法 JSON 回 ERROR/BAD_PACKET 而非崩溃");
        server.onLine(a, request("CREATE_ROOM", "bad-diff", difficulty("hell")));
        check("BAD_REQUEST".equals(errorCode(ra.last()))
                && "bad-diff".equals(packet(ra.last()).get("request_id")), "非法难度回显 request_id");
        server.onLine(a, request("CREATE_ROOM", "c1", difficulty("easy")));
        String roomCode = (String) packet(ra.last()).get("room_code");

        Recorder rb = new Recorder();
        Session b = new Session(rb);
        Map<String, Object> wrongDifficulty = Json.map();
        wrongDifficulty.put("room_code", roomCode);
        wrongDifficulty.put("difficulty", "hard");
        server.onLine(b, request("JOIN_ROOM", "j-wrong", wrongDifficulty));
        check("ERROR".equals(packet(rb.last()).get("type"))
                && "BAD_REQUEST".equals(errorCode(rb.last())), "加入难度不符被拒绝");
        check(Json.object(packet(rb.last()).get("payload")).get("message").toString().contains("难度"),
                "错误信息可定位");

        Map<String, Object> rightJoin = Json.map();
        rightJoin.put("room_code", roomCode);
        rightJoin.put("difficulty", "easy");
        server.onLine(b, request("JOIN_ROOM", "j-ok", rightJoin));
        Recorder rc = new Recorder();
        Session c = new Session(rc);
        server.onLine(c, request("JOIN_ROOM", "j-full", rightJoin));
        check("ERROR".equals(packet(rc.last()).get("type")), "第三人加入被拒绝（房间满）");

        server.onLine(a, request("PING", "ping-1", Json.map()));
        check("PONG".equals(packet(ra.last()).get("type"))
                && "ping-1".equals(packet(ra.last()).get("request_id")), "PING/PONG 回显");
        server.onLine(a, request("UNKNOWN_TYPE", "u1", Json.map()));
        check("UNSUPPORTED".equals(errorCode(ra.last())), "未知消息类型回 UNSUPPORTED");

        MatchServer timed = new MatchServer();
        Recorder rd = new Recorder();
        Recorder re = new Recorder();
        Session d = new Session(rd);
        Session e = new Session(re);
        timed.onLine(d, request("CREATE_ROOM", "t1", difficulty("normal")));
        String timedRoom = (String) packet(rd.last()).get("room_code");
        Map<String, Object> timedJoin = Json.map();
        timedJoin.put("room_code", timedRoom);
        timedJoin.put("difficulty", "normal");
        timed.onLine(e, request("JOIN_ROOM", "t2", timedJoin));
        timed.startWatchdog(150);
        long deadline = System.currentTimeMillis() + 5000;
        while ((rd.count("ABORT") == 0 || re.count("ABORT") == 0)
                && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        check(rd.count("ABORT") == 1 && re.count("ABORT") == 1, "心跳超时双方各收到一次 ABORT");
        check(Json.object(packet(rd.ofType("ABORT")).get("payload")).get("message").equals("心跳超时")
                        && Json.object(packet(re.ofType("ABORT")).get("payload")).get("message").equals("心跳超时"),
                "ABORT 原因为心跳超时");
        check(packet(rd.ofType("ABORT")).get("room_code").equals(timedRoom)
                        && packet(re.ofType("ABORT")).get("room_code").equals(timedRoom),
                "ABORT 携带房间码");
        timed.stop();
    }

    private static String scorePacket(String matchId, String type, int score, long seq, String scoreKey) {
        Map<String, Object> payload = Json.map();
        payload.put(scoreKey, (long) score);
        Map<String, Object> packet = Json.map();
        packet.put("type", type);
        packet.put("payload", payload);
        packet.put("match_id", matchId);
        packet.put("seq", seq);
        return Json.write(packet);
    }

    private static void testCloudHttp() throws Exception {
        Path dir = Files.createTempDirectory("aircombat-http-");
        RankStore store = new FileRankStore(dir.resolve("cloud-ranks.json"));
        HttpServer http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/api/ranks", new CloudRankHandler(store));
        java.util.concurrent.ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "selftest-http");
            thread.setDaemon(true);
            return thread;
        });
        http.setExecutor(executor);
        http.start();
        int port = http.getAddress().getPort();
        HttpClient client = HttpClient.newHttpClient();
        String origin = "http://127.0.0.1:" + port;
        try {
            String record = Json.write(new RankRecord("rec-1", "林巧", 980, "hard", 1700000000000L).toMap());
            HttpResponse<String> created = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks"))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(record, StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(created.statusCode() == 201, "首次上传返回 201");
            Map<String, Object> reply = Json.object(Json.parse(created.body()));
            check(Boolean.TRUE.equals(reply.get("ok")) && "rec-1".equals(reply.get("record_id")),
                    "上传确认含 ok 与 record_id");

            HttpResponse<String> repeated = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks"))
                    .POST(HttpRequest.BodyPublishers.ofString(record, StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(repeated.statusCode() == 200, "重复同 ID 返回 200");

            HttpResponse<String> bad = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks"))
                    .POST(HttpRequest.BodyPublishers.ofString("{\"score\":-1}", StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(bad.statusCode() == 400 && Json.object(Json.parse(bad.body())).containsKey("code"),
                    "非法入参 400 + 结构化错误");

            HttpResponse<String> list = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks?difficulty=hard")).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            Map<String, Object> body = Json.object(Json.parse(list.body()));
            check(list.statusCode() == 200 && "hard".equals(body.get("difficulty")), "GET 返回难度");
            check(((List<?>) body.get("records")).size() == 1, "重复上传只留一条");
            check("林巧".equals(Json.object(((List<?>) body.get("records")).get(0)).get("player_name")),
                    "中文姓名按 UTF-8 往返");

            HttpResponse<String> missing = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks")).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(missing.statusCode() == 400, "GET 缺少 difficulty 返回 400");

            HttpResponse<String> empty = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks?difficulty=easy")).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(empty.statusCode() == 200
                    && ((List<?>) Json.object(Json.parse(empty.body())).get("records")).isEmpty(),
                    "无记录返回成功空榜");

            for (int i = 0; i < 25; i++) {
                store.insert(new RankRecord("bulk-" + i, "P" + i, i, "hard", 1000L + i));
            }
            HttpResponse<String> capped = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks?difficulty=hard")).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            List<?> records = (List<?>) Json.object(Json.parse(capped.body())).get("records");
            check(records.size() == CloudRankHandler.TOP_N, "云榜最多返回 20 条");
            check(((Number) Json.object(records.get(0)).get("score")).longValue() == 980L,
                    "服务端按分数降序");
        } finally {
            http.stop(0);
            executor.shutdownNow();
        }
    }

    private static void testCloudHttpServerError() throws Exception {
        RankStore broken = new RankStore() {
            @Override
            public boolean insert(RankRecord record) {
                throw new IllegalStateException("模拟存储故障");
            }

            @Override
            public List<RankRecord> list(String difficulty, int limit) {
                throw new IllegalStateException("模拟存储故障");
            }

            @Override
            public String description() {
                return "broken store for self-test";
            }
        };
        HttpServer http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/api/ranks", new CloudRankHandler(broken));
        java.util.concurrent.ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "selftest-http-error");
            thread.setDaemon(true);
            return thread;
        });
        http.setExecutor(executor);
        http.start();
        String origin = "http://127.0.0.1:" + http.getAddress().getPort();
        HttpClient client = HttpClient.newHttpClient();
        try {
            HttpResponse<String> badPost = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks"))
                    .POST(HttpRequest.BodyPublishers.ofString("not-json", StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(badPost.statusCode() == 400
                            && "BAD_REQUEST".equals(Json.object(Json.parse(badPost.body())).get("code")),
                    "非法 JSON 上传回 400/BAD_REQUEST");

            HttpResponse<String> badDifficulty = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks?difficulty=hell")).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(badDifficulty.statusCode() == 400
                            && "BAD_REQUEST".equals(Json.object(Json.parse(badDifficulty.body())).get("code")),
                    "非法难度拉取回 400/BAD_REQUEST");

            String record = Json.write(new RankRecord("rec-x", "Q", 100, "easy", 1000).toMap());
            HttpResponse<String> failedUpload = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks"))
                    .POST(HttpRequest.BodyPublishers.ofString(record, StandardCharsets.UTF_8)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(failedUpload.statusCode() == 500
                            && "INTERNAL".equals(Json.object(Json.parse(failedUpload.body())).get("code")),
                    "存储写故障回 500/INTERNAL 而非崩溃");

            HttpResponse<String> failedList = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks?difficulty=easy")).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(failedList.statusCode() == 500, "存储读故障回 500");

            HttpResponse<String> badMethod = client.send(HttpRequest.newBuilder(
                            URI.create(origin + "/api/ranks"))
                    .method("DELETE", HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            check(badMethod.statusCode() == 405
                            && "METHOD_NOT_ALLOWED".equals(Json.object(Json.parse(badMethod.body())).get("code")),
                    "不支持的方法回 405 且服务仍可用");
        } finally {
            http.stop(0);
            executor.shutdownNow();
        }
    }
}
