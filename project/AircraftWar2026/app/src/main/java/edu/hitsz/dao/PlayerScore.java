package edu.hitsz.dao;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 一局成绩的记录实体。只保存数据，不持有 Context、Activity 或 View。
 *
 * <p>recordId 一局生成一次，重试沿用；同名、同分、同一秒完成的记录不合并。
 * 排序口径与 SQLite 查询保持一致：分数降序、完成时间升序、recordId 升序。</p>
 *
 * @author Q（林巧）
 */
public class PlayerScore implements Comparable<PlayerScore> {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final String recordId;
    private final String playerName;
    private final int score;
    private final String difficulty;
    private final long playedAt;

    public PlayerScore(String recordId, String playerName, int score, String difficulty, long playedAt) {
        if (recordId == null || recordId.trim().isEmpty()) {
            throw new IllegalArgumentException("recordId must not be empty");
        }
        if (playerName == null || playerName.trim().isEmpty()) {
            throw new IllegalArgumentException("playerName must not be empty");
        }
        if (score < 0) {
            throw new IllegalArgumentException("score must not be negative");
        }
        if (!("easy".equals(difficulty) || "normal".equals(difficulty) || "hard".equals(difficulty))) {
            throw new IllegalArgumentException("difficulty must be easy, normal or hard");
        }
        if (playedAt < 0) {
            throw new IllegalArgumentException("playedAt must not be negative");
        }
        this.recordId = recordId.trim();
        this.playerName = playerName.trim();
        this.score = score;
        this.difficulty = difficulty;
        this.playedAt = playedAt;
    }

    /** 便捷构造：自动生成 recordId 与完成时间，供真实对局和开发测试使用。 */
    public PlayerScore(String playerName, int score, String difficulty) {
        this(UUID.randomUUID().toString(), playerName, score, difficulty, System.currentTimeMillis());
    }

    public String getRecordId() {
        return recordId;
    }

    public String getPlayerName() {
        return playerName;
    }

    public int getScore() {
        return score;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public long getPlayedAt() {
        return playedAt;
    }

    /** 日期文字由 playedAt 格式化，不另存一个时间源。 */
    public String getDate() {
        return DATE_FORMAT.format(Instant.ofEpochMilli(playedAt).atZone(ZoneId.systemDefault()));
    }

    @Override
    public String toString() {
        return String.format("%-10s %-8d %s", playerName, score, getDate());
    }

    @Override
    public int compareTo(PlayerScore other) {
        int byScore = Integer.compare(other.score, this.score);
        if (byScore != 0) return byScore;
        int byTime = Long.compare(this.playedAt, other.playedAt);
        if (byTime != 0) return byTime;
        return this.recordId.compareTo(other.recordId);
    }
}
