package edu.hitsz.aircraftwar2026.network;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** Builds lobby requests using the draft contract in the engineering notes. */
public final class LobbyRequests {
    private LobbyRequests() {
    }

    public static String ping() throws JSONException {
        return encode("PING", new JSONObject());
    }

    public static String createRoom(String difficulty) throws JSONException {
        JSONObject payload = new JSONObject();
        payload.put("difficulty", requireDifficulty(difficulty));
        return encode("CREATE_ROOM", payload);
    }

    public static String joinRoom(String roomCode, String difficulty) throws JSONException {
        if (roomCode == null || roomCode.trim().isEmpty()) {
            throw new IllegalArgumentException("房间码不能为空");
        }
        JSONObject payload = new JSONObject();
        payload.put("room_code", roomCode.trim());
        payload.put("difficulty", requireDifficulty(difficulty));
        return encode("JOIN_ROOM", payload);
    }

    public static String ready(String roomCode) throws JSONException {
        if (roomCode == null || roomCode.trim().isEmpty()) {
            throw new IllegalArgumentException("房间码不能为空");
        }
        JSONObject packet = new JSONObject(encode("READY", new JSONObject()));
        packet.put("room_code", roomCode);
        return packet.toString();
    }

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

    private static String requireDifficulty(String difficulty) {
        if (!"easy".equals(difficulty)
                && !"normal".equals(difficulty)
                && !"hard".equals(difficulty)) {
            throw new IllegalArgumentException("无效难度");
        }
        return difficulty;
    }

    private static String encode(String type, JSONObject payload) throws JSONException {
        JSONObject packet = new JSONObject();
        packet.put("type", type);
        packet.put("request_id", UUID.randomUUID().toString());
        packet.put("payload", payload);
        return packet.toString();
    }
}
