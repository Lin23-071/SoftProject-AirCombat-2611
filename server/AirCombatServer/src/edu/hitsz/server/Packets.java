package edu.hitsz.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Server -> client packets. Every packet carries payload: the client calls getJSONObject("payload") first. */
public final class Packets {
    private Packets() {
    }

    private static Map<String, Object> base(String type, Map<String, Object> payload, String extraKey, Object extraValue) {
        Map<String, Object> packet = Json.map();
        packet.put("type", type);
        if (extraKey != null) {
            packet.put(extraKey, extraValue);
        }
        packet.put("payload", payload == null ? Json.map() : payload);
        return packet;
    }

    private static String line(Map<String, Object> packet) {
        return Json.write(packet);
    }

    public static String pong(String requestId, Map<String, Object> payload) {
        Map<String, Object> packet = base("PONG", payload, "request_id", requestId);
        return line(packet);
    }

    public static String error(String requestId, String code, String message) {
        Map<String, Object> payload = Json.map();
        payload.put("code", code);
        payload.put("message", message);
        return line(base("ERROR", payload, "request_id", requestId));
    }

    public static String roomState(Room room, String selfId, String requestId) {
        Map<String, Object> payload = Json.map();
        payload.put("difficulty", room.difficulty);
        List<Object> members = new ArrayList<>();
        for (String playerId : room.playerIds()) {
            Map<String, Object> member = Json.map();
            member.put("player_id", playerId);
            member.put("ready", room.isReady(playerId));
            members.add(member);
        }
        payload.put("members", members);
        Map<String, Object> packet = base("ROOM_STATE", payload, "room_code", room.roomCode);
        packet.put("player_id", selfId);
        if (requestId != null) {
            packet.put("request_id", requestId);
        }
        return line(packet);
    }

    public static String start(Room room) {
        Map<String, Object> payload = Json.map();
        payload.put("player_ids", new ArrayList<Object>(room.playerIds()));
        payload.put("difficulty", room.difficulty);
        Map<String, Object> packet = base("START", payload, "match_id", room.matchId);
        packet.put("room_code", room.roomCode);
        return line(packet);
    }

    public static String opponent(String type, Room room, String playerId, int score, long seq) {
        Map<String, Object> payload = Json.map();
        payload.put("OPPONENT_OVER".equals(type) ? "final_score" : "score", (long) score);
        Map<String, Object> packet = base(type, payload, "match_id", room.matchId);
        packet.put("player_id", playerId);
        packet.put("seq", seq);
        return line(packet);
    }

    public static String result(Room room) {
        Map<String, Object> payload = Json.map();
        Map<String, Object> scores = new LinkedHashMap<>();
        for (String playerId : room.playerIds()) {
            scores.put(playerId, (long) room.finalScore(playerId));
        }
        payload.put("scores", scores);
        payload.put("winner_id", room.winnerId());
        return line(base("RESULT", payload, "match_id", room.matchId));
    }

    public static String abort(Room room, String message) {
        Map<String, Object> payload = Json.map();
        payload.put("message", message);
        Map<String, Object> packet = base("ABORT", payload, "room_code", room.roomCode);
        if (room.matchId != null) {
            packet.put("match_id", room.matchId);
        }
        return line(packet);
    }
}
