package edu.hitsz.aircraftwar2026.network;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Draft ROOM_STATE shape is documented in the engineering notes. */
public final class LobbyMessages {
    private LobbyMessages() {
    }

    public static MatchStart readStart(JSONObject packet) throws JSONException {
        JSONObject payload = packet.getJSONObject("payload");
        JSONArray players = payload.getJSONArray("player_ids");
        if (players.length() != 2) {
            throw new JSONException("START 必须包含两名玩家");
        }
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < players.length(); i++) {
            Object id = players.get(i);
            if (!(id instanceof String)) {
                throw new JSONException("玩家编号必须是字符串");
            }
            ids.add((String) id);
        }
        try {
            return new MatchStart(requiredText(packet, "match_id"),
                    requiredText(packet, "room_code"),
                    requiredText(payload, "difficulty"), ids);
        } catch (IllegalArgumentException error) {
            throw new JSONException(error.getMessage());
        }
    }

    public static RoomState readRoomState(JSONObject packet) throws JSONException {
        JSONObject payload = packet.getJSONObject("payload");
        JSONArray members = payload.getJSONArray("members");
        if (members.length() < 1 || members.length() > 2) {
            throw new JSONException("房间成员必须为一到两人");
        }
        List<RoomState.Member> result = new ArrayList<>();
        try {
            for (int i = 0; i < members.length(); i++) {
                JSONObject member = members.getJSONObject(i);
                Object ready = member.get("ready");
                if (!(ready instanceof Boolean)) {
                    throw new JSONException("ready 必须是布尔值");
                }
                result.add(new RoomState.Member(requiredText(member, "player_id"),
                        (Boolean) ready));
            }
            return new RoomState(requiredText(packet, "room_code"),
                    requiredText(packet, "player_id"),
                    requiredText(payload, "difficulty"), result);
        } catch (IllegalArgumentException error) {
            throw new JSONException(error.getMessage());
        }
    }

    public static String requiredText(JSONObject packet, String field) throws JSONException {
        Object value = packet.get(field);
        if (!(value instanceof String) || ((String) value).trim().isEmpty()) {
            throw new JSONException(field + " 必须是非空字符串");
        }
        return (String) value;
    }
}
