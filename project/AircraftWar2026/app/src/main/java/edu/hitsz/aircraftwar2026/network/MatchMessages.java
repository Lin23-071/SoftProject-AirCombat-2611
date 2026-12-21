package edu.hitsz.aircraftwar2026.network;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

// 职责：对局消息解码：读取对手比分、结束与 RESULT，严格验证非负整数和字段类型；是否接受该局、序号与锁分由 OnlineMatchState 判断。
public final class MatchMessages {
    // 职责：解析后的对手值快照；真正是否接受还须经过当前对局状态检查。
    public static final class OpponentUpdate {
        public final String matchId, playerId;
        public final int score;
        public final long seq;
        public final boolean ended;

        // 固定解析得到的来源身份、序号、分数和结束标记。
        private OpponentUpdate(String matchId, String playerId, int score, long seq, boolean ended) {
            this.matchId = matchId;
            this.playerId = playerId;
            this.score = score;
            this.seq = seq;
            this.ended = ended;
        }
    }

    // 禁止实例化；对局报文通过静态解析入口处理。
    private MatchMessages() { }

    // 解析指定对局、来源玩家、序号和分数；结束消息读取 final_score，普通消息读取 score。
    public static OpponentUpdate readOpponent(JSONObject packet, boolean ended) throws JSONException {
        JSONObject payload = packet.getJSONObject("payload");
        return new OpponentUpdate(LobbyMessages.requiredText(packet, "match_id"),
                LobbyMessages.requiredText(packet, "player_id"),
                score(payload, ended ? "final_score" : "score"),
                nonnegativeInteger(packet, "seq"), ended);
    }

    // 解析恰好两名玩家的分数及胜者；平局 winner_id 必须是 JSON null，交给 MatchResult 校验一致性。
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

    // 读取非负整数分数并检查 int 上限，拒绝小数、数值字符串和溢出。
    private static int score(JSONObject object, String key) throws JSONException {
        long score = nonnegativeInteger(object, key);
        if (score > Integer.MAX_VALUE) throw new JSONException("得分超出范围");
        return (int) score;
    }

    // 只接受真正整数类型且非负的 JSON 数字，避免宽松转换吞掉协议错误。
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
