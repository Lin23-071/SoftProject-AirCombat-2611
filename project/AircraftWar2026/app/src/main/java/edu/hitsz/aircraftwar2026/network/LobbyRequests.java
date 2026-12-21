package edu.hitsz.aircraftwar2026.network;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** Builds lobby requests using the draft contract in the engineering notes. */
// 职责：客户端请求 JSON 工厂：生成 PING、建房、入房、准备、比分及结束消息，并分配 request_id。这里只编码，SocketClient 才负责换行与发送。
public final class LobbyRequests {
    // 禁止实例化；客户端请求只通过具名静态工厂方法生成。
    private LobbyRequests() {
    }

    // 生成带独立 request_id 的 PING，供手动连通检查或自动心跳使用。
    public static String ping() throws JSONException {
        return encode("PING", new JSONObject());
    }

    // 校验难度并生成 CREATE_ROOM 请求，具体房间号由服务端返回。
    public static String createRoom(String difficulty) throws JSONException {
        JSONObject payload = new JSONObject();
        payload.put("difficulty", requireDifficulty(difficulty));
        return encode("CREATE_ROOM", payload);
    }

    // 把目标房间号和难度放入 JOIN_ROOM 的 payload。
    public static String joinRoom(String roomCode, String difficulty) throws JSONException {
        if (roomCode == null || roomCode.trim().isEmpty()) {
            throw new IllegalArgumentException("房间码不能为空");
        }
        JSONObject payload = new JSONObject();
        payload.put("room_code", roomCode.trim());
        payload.put("difficulty", requireDifficulty(difficulty));
        return encode("JOIN_ROOM", payload);
    }

    // 生成当前房间的 READY 请求，房间号位于根对象。
    public static String ready(String roomCode) throws JSONException {
        if (roomCode == null || roomCode.trim().isEmpty()) {
            throw new IllegalArgumentException("房间码不能为空");
        }
        JSONObject packet = new JSONObject(encode("READY", new JSONObject()));
        packet.put("room_code", roomCode);
        return packet.toString();
    }

    // 按 ended 选择 SCORE 或 GAME_OVER；在根对象带 match_id、seq，payload 使用 score 或 final_score。
    public static String score(String matchId, int score, long seq, boolean ended)
            throws JSONException {
        if (matchId == null || matchId.trim().isEmpty() || score < 0 || seq < 0) {
            throw new IllegalArgumentException("无效对局得分请求");
        }
        JSONObject payload = new JSONObject();
        payload.put(ended ? "final_score" : "score", score);
        JSONObject packet = new JSONObject(encode(ended ? "GAME_OVER" : "SCORE", payload));
        packet.put("match_id", matchId);
        packet.put("seq", seq);
        return packet.toString();
    }

    // 限制难度为协议约定的三种值，不发送任意字符串。
    private static String requireDifficulty(String difficulty) {
        if (!"easy".equals(difficulty)
                && !"normal".equals(difficulty)
                && !"hard".equals(difficulty)) {
            throw new IllegalArgumentException("无效难度");
        }
        return difficulty;
    }

    // 统一封装 type、UUID request_id 与 payload；JSON 库负责转义，报文换行交给 SocketClient。
    private static String encode(String type, JSONObject payload) throws JSONException {
        JSONObject packet = new JSONObject();
        packet.put("type", type);
        packet.put("request_id", UUID.randomUUID().toString());
        packet.put("payload", payload);
        return packet.toString();
    }
}
