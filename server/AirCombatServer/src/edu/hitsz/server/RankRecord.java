package edu.hitsz.server;

import java.util.Map;

/** Wire-side score entity; fields match the Android RankRecord / cloud DTO. */
public final class RankRecord implements Comparable<RankRecord> {
    public final String recordId;
    public final String playerName;
    public final int score;
    public final String difficulty;
    public final long playedAt;

    public RankRecord(String recordId, String playerName, int score, String difficulty, long playedAt) {
        if (recordId == null || recordId.trim().isEmpty()) {
            throw new IllegalArgumentException("record_id 不能为空");
        }
        if (playerName == null || playerName.trim().isEmpty()) {
            throw new IllegalArgumentException("player_name 不能为空");
        }
        if (score < 0) {
            throw new IllegalArgumentException("score 不能为负");
        }
        if (!isDifficulty(difficulty)) {
            throw new IllegalArgumentException("difficulty 只能是 easy / normal / hard");
        }
        if (playedAt < 0) {
            throw new IllegalArgumentException("played_at 不能为负");
        }
        this.recordId = recordId;
        this.playerName = playerName;
        this.score = score;
        this.difficulty = difficulty;
        this.playedAt = playedAt;
    }

    public static boolean isDifficulty(String value) {
        return "easy".equals(value) || "normal".equals(value) || "hard".equals(value);
    }

    public static RankRecord fromMap(Map<String, Object> map) {
        long score = Json.integer(map, "score");
        // 先检查 long 的完整范围，再转成 int；否则很小的负数可能被截成 0 或正数。
        if (score < 0 || score > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("score 必须是 0 到 " + Integer.MAX_VALUE + " 的整数");
        }
        return new RankRecord(Json.text(map, "record_id"), Json.text(map, "player_name"),
                (int) score, Json.text(map, "difficulty"), Json.integer(map, "played_at"));
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = Json.map();
        map.put("record_id", recordId);
        map.put("player_name", playerName);
        map.put("score", (long) score);
        map.put("difficulty", difficulty);
        map.put("played_at", playedAt);
        return map;
    }

    @Override
    public int compareTo(RankRecord other) {
        int byScore = Integer.compare(other.score, score);
        if (byScore != 0) {
            return byScore;
        }
        int byTime = Long.compare(playedAt, other.playedAt);
        return byTime != 0 ? byTime : recordId.compareTo(other.recordId);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RankRecord && recordId.equals(((RankRecord) other).recordId);
    }

    @Override
    public int hashCode() {
        return recordId.hashCode();
    }
}
