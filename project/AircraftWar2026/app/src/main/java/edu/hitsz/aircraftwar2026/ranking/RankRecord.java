package edu.hitsz.aircraftwar2026.ranking;

import java.util.Comparator;

/** 页面使用的不可变成绩快照，由数据接线层与 Q 的 PlayerScore 互相转换。 */
public final class RankRecord {
    public static final Comparator<RankRecord> ORDER = Comparator
            .comparingInt(RankRecord::getScore).reversed()
            .thenComparingLong(RankRecord::getPlayedAt)
            .thenComparing(RankRecord::getRecordId);
    private final String recordId, playerName, difficulty;
    private final int score;
    private final long playedAt;

    public RankRecord(String recordId, String playerName, int score, String difficulty, long playedAt) {
        if (recordId == null || recordId.isEmpty() || playerName == null || playerName.trim().isEmpty()
                || score < 0 || playedAt < 0 || !("easy".equals(difficulty)
                || "normal".equals(difficulty) || "hard".equals(difficulty))) {
            throw new IllegalArgumentException("Invalid score record");
        }
        this.recordId = recordId;
        this.playerName = playerName.trim();
        this.score = score;
        this.difficulty = difficulty;
        this.playedAt = playedAt;
    }
    public String getRecordId() { return recordId; }
    public String getPlayerName() { return playerName; }
    public int getScore() { return score; }
    public String getDifficulty() { return difficulty; }
    public long getPlayedAt() { return playedAt; }
}
