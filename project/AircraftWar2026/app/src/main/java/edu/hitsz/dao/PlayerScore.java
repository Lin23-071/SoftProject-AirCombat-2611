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
// 职责：数据层的一条成绩：保存记录 ID、姓名、分数、难度和时间，并定义排序。它是数据对象，真正读写文件或数据库的是 ScoreDao 实现。
public class PlayerScore implements Comparable<PlayerScore> {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final String recordId;
    private final String playerName;
    private final int score;
    private final String difficulty;
    private final long playedAt;

    // 创建数据层成绩对象；记录 ID 与时间用于防重、查询和稳定排序。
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
    // 创建数据层成绩对象；记录 ID 与时间用于防重、查询和稳定排序。
    public PlayerScore(String playerName, int score, String difficulty) {
        this(UUID.randomUUID().toString(), playerName, score, difficulty, System.currentTimeMillis());
    }

    // 读取稳定记录 ID；保存重试与删除都依据它，而不依赖姓名或列表名次。
    public String getRecordId() {
        return recordId;
    }

    // 读取玩家姓名，只作为展示字段，不作为成绩身份。
    public String getPlayerName() {
        return playerName;
    }

    // 读取该局最终分数。
    public int getScore() {
        return score;
    }

    // 读取该局难度，供分类查询与上传使用。
    public String getDifficulty() {
        return difficulty;
    }

    // 读取该局毫秒时间戳，参与同分排序。
    public long getPlayedAt() {
        return playedAt;
    }

    /** 日期文字由 playedAt 格式化，不另存一个时间源。 */
    // 将记录时间转换为日期表示，供兼容展示使用。
    public String getDate() {
        return DATE_FORMAT.format(Instant.ofEpochMilli(playedAt).atZone(ZoneId.systemDefault()));
    }

    // 生成该成绩的文本表示，供显示或调试。
    @Override
    public String toString() {
        return String.format("%-10s %-8d %s", playerName, score, getDate());
    }

    // 按分数降序、时间及记录 ID 的约定比较，保证同分记录排序稳定。
    @Override
    public int compareTo(PlayerScore other) {
        int byScore = Integer.compare(other.score, this.score);
        if (byScore != 0) return byScore;
        int byTime = Long.compare(this.playedAt, other.playedAt);
        if (byTime != 0) return byTime;
        return this.recordId.compareTo(other.recordId);
    }
}
