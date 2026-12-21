package edu.hitsz.server;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

/** Standalone protocol client for Q / 卷 to exercise the server without Android devices. */
public final class TestClient implements AutoCloseable {
    private final Socket socket;
    private final BufferedReader reader;
    private final BufferedWriter writer;

    public TestClient(String host, int port) throws IOException {
        socket = new Socket(host, port);
        reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
    }

    public void send(String type, Map<String, Object> payload, String topKey, Object topValue) {
        Map<String, Object> packet = Json.map();
        packet.put("type", type);
        packet.put("request_id", UUID.randomUUID().toString());
        packet.put("payload", payload == null ? Json.map() : payload);
        if (topKey != null) {
            packet.put(topKey, topValue);
        }
        sendRaw(Json.write(packet));
    }

    public void send(String type, Map<String, Object> payload) {
        send(type, payload, null, null);
    }

    public void sendRaw(String line) {
        try {
            writer.write(line);
            writer.newLine();
            writer.flush();
        } catch (IOException error) {
            throw new IllegalStateException("发送失败：" + error.getMessage(), error);
        }
    }

    public Map<String, Object> recv() {
        try {
            String line = reader.readLine();
            if (line == null) {
                throw new IllegalStateException("服务端断开连接");
            }
            System.out.println("  <- " + line);
            return Json.object(Json.parse(line));
        } catch (IOException error) {
            throw new IllegalStateException("接收失败：" + error.getMessage(), error);
        }
    }

    public Map<String, Object> recvType(String type) {
        for (int i = 0; i < 12; i++) {
            Map<String, Object> packet = recv();
            if (type.equals(packet.get("type"))) {
                return packet;
            }
        }
        throw new IllegalStateException("连续 12 条报文内未收到 " + type);
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // already closed
        }
    }

    private static Map<String, Object> difficulty(String value) {
        Map<String, Object> payload = Json.map();
        payload.put("difficulty", value);
        return payload;
    }

    private static Map<String, Object> score(Map<String, Object> packet, int score, long seq, boolean ended) {
        Map<String, Object> payload = Json.map();
        payload.put(ended ? "final_score" : "score", (long) score);
        Map<String, Object> request = Json.map();
        request.put("type", ended ? "GAME_OVER" : "SCORE");
        request.put("payload", payload);
        request.put("match_id", packet.get("match_id"));
        request.put("seq", seq);
        return request;
    }

    /** One-process, two-connection full match; mirrors what two emulators will do. */
    public static void runDual(String host, int port, String difficulty) throws Exception {
        try (TestClient a = new TestClient(host, port); TestClient b = new TestClient(host, port)) {
            a.send("CREATE_ROOM", difficulty(difficulty));
            Map<String, Object> room = a.recvType("ROOM_STATE");
            String roomCode = (String) room.get("room_code");
            System.out.println("[dual] 房间 " + roomCode);

            Map<String, Object> join = Json.map();
            join.put("room_code", roomCode);
            join.put("difficulty", difficulty);
            b.send("JOIN_ROOM", join);
            b.recvType("ROOM_STATE");
            a.recvType("ROOM_STATE");

            a.send("READY", Json.map(), "room_code", roomCode);
            b.send("READY", Json.map(), "room_code", roomCode);
            Map<String, Object> startA = a.recvType("START");
            Map<String, Object> startB = b.recvType("START");
            if (!startA.get("match_id").equals(startB.get("match_id"))) {
                throw new IllegalStateException("两端 START 的 match_id 不一致");
            }
            System.out.println("[dual] 对局 " + startA.get("match_id"));

            a.sendRaw(Json.write(score(startA, 100, 1, false)));
            b.recvType("OPPONENT_SCORE");
            a.sendRaw(Json.write(score(startA, 120, 2, true)));
            b.recvType("OPPONENT_OVER");
            b.sendRaw(Json.write(score(startB, 150, 1, false)));
            a.recvType("OPPONENT_SCORE");
            b.sendRaw(Json.write(score(startB, 150, 2, true)));
            Map<String, Object> resultA = a.recvType("RESULT");
            Map<String, Object> resultB = b.recvType("RESULT");
            if (!Json.write(resultA).equals(Json.write(resultB))) {
                throw new IllegalStateException("两端 RESULT 不一致");
            }
            System.out.println("[dual] 两端结果一致：" + Json.write(
                    Json.object(resultA.get("payload")).get("scores")));
        }
        System.out.println("DUAL CLIENT OK");
    }

    public static void main(String[] args) throws Exception {
        String host = "127.0.0.1";
        int port = 8888;
        String difficulty = "normal";
        String roomCode = null;
        boolean dual = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--host": host = args[++i]; break;
                case "--port": port = Integer.parseInt(args[++i]); break;
                case "--difficulty": difficulty = args[++i]; break;
                case "--room": roomCode = args[++i]; break;
                case "--dual": dual = true; break;
                default: throw new IllegalArgumentException("未知参数：" + args[i]);
            }
        }
        if (!RankRecord.isDifficulty(difficulty)) {
            throw new IllegalArgumentException("难度只能是 easy / normal / hard");
        }
        if (dual) {
            runDual(host, port, difficulty);
            return;
        }
        try (TestClient client = new TestClient(host, port)) {
            if (roomCode == null) {
                client.send("CREATE_ROOM", difficulty(difficulty));
                Map<String, Object> room = client.recvType("ROOM_STATE");
                roomCode = (String) room.get("room_code");
                System.out.println("已创建房间 " + roomCode + "，另一客户端用 --room " + roomCode + " 加入");
            } else {
                Map<String, Object> join = Json.map();
                join.put("room_code", roomCode);
                join.put("difficulty", difficulty);
                client.send("JOIN_ROOM", join);
                client.recvType("ROOM_STATE");
            }
            client.send("READY", Json.map(), "room_code", roomCode);
            Map<String, Object> start = client.recvType("START");
            System.out.println("对局开始 " + start.get("match_id"));
            client.sendRaw(Json.write(score(start, 100, 1, false)));
            client.sendRaw(Json.write(score(start, 100, 2, true)));
            client.recvType("RESULT");
            System.out.println("TEST CLIENT OK");
        }
    }
}
