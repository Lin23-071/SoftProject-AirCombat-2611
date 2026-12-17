package edu.hitsz.aircraftwar2026.network;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Validated, immutable server result; scores are keyed by player identity. */
public final class MatchResult {
    public final String matchId;
    public final Map<String, Integer> scores;
    public final String winnerId;

    public MatchResult(String matchId, Map<String, Integer> scores, String winnerId) {
        if (matchId == null || matchId.trim().isEmpty() || scores == null || scores.size() != 2) {
            throw new IllegalArgumentException("结果必须包含本局编号和两名玩家的得分");
        }
        Integer first = null;
        int max = -1;
        String best = null;
        boolean tied = false;
        for (Map.Entry<String, Integer> entry : scores.entrySet()) {
            if (entry.getKey() == null || entry.getKey().trim().isEmpty()
                    || entry.getValue() == null || entry.getValue() < 0) {
                throw new IllegalArgumentException("结果包含无效玩家或得分");
            }
            int score = entry.getValue();
            if (first != null && first == score) tied = true;
            first = score;
            if (score > max) {
                max = score;
                best = entry.getKey();
            }
        }
        if (tied ? winnerId != null : !best.equals(winnerId)) {
            throw new IllegalArgumentException("胜者与双方得分不一致");
        }
        this.matchId = matchId;
        this.scores = Collections.unmodifiableMap(new LinkedHashMap<>(scores));
        this.winnerId = winnerId;
    }
}
