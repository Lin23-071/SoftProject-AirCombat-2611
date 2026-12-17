package edu.hitsz.aircraftwar2026.network;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MatchMessages {
    public static final class OpponentUpdate {
        public final String matchId, playerId;
        public final int score;
        public final long seq;
        public final boolean ended;

        private OpponentUpdate(String matchId, String playerId, int score, long seq, boolean ended) {
            this.matchId = matchId;
            this.playerId = playerId;
            this.score = score;
            this.seq = seq;
            this.ended = ended;
        }
    }

    private MatchMessages() { }

    public static OpponentUpdate readOpponent(JSONObject packet, boolean ended) throws JSONException {
        JSONObject payload = packet.getJSONObject("payload");
        return new OpponentUpdate(LobbyMessages.requiredText(packet, "match_id"),
                LobbyMessages.requiredText(packet, "player_id"),
                score(payload, ended ? "final_score" : "score"),
                nonnegativeInteger(packet, "seq"), ended);
    }

    public static MatchResult readResult(JSONObject packet) throws JSONException {
        JSONObject payload = packet.getJSONObject("payload");
        JSONObject scores = payload.getJSONObject("scores");
        if (scores.length() != 2) throw new JSONException("结果必须包含两名玩家");
        Map<String, Integer> values = new LinkedHashMap<>();
        Iterator<String> ids = scores.keys();
        while (ids.hasNext()) {
            String id = ids.next();
            values.put(id, score(scores, id));
        }
        Object winner = payload.get("winner_id");
        if (winner != JSONObject.NULL && !(winner instanceof String)) {
            throw new JSONException("winner_id 必须是玩家编号或 null");
        }
        try {
            return new MatchResult(LobbyMessages.requiredText(packet, "match_id"),
                    values, winner == JSONObject.NULL ? null : (String) winner);
        } catch (IllegalArgumentException error) {
            throw new JSONException(error.getMessage());
        }
    }

    private static int score(JSONObject object, String key) throws JSONException {
        long score = nonnegativeInteger(object, key);
        if (score > Integer.MAX_VALUE) throw new JSONException("得分超出范围");
        return (int) score;
    }

    private static long nonnegativeInteger(JSONObject object, String key) throws JSONException {
        Object value = object.get(key);
        if (!(value instanceof Integer) && !(value instanceof Long)) {
            throw new JSONException(key + " 必须是整数");
        }
        long number = ((Number) value).longValue();
        if (number < 0) throw new JSONException(key + " 不能为负数");
        return number;
    }
}
