package edu.hitsz.aircraftwar2026.ranking;

import java.util.Comparator;

/** 页面使用的不可变成绩快照，由数据接线层与 Q 的 PlayerScore 互相转换。 */
// 职责：页面使用的不可变成绩数据：包含稳定记录 ID 和排序口径，本身不保存数据。通过 RankingStoreAdapter 与数据层 PlayerScore 互转。
public final class RankRecord {
    public static final Comparator<RankRecord> ORDER = Comparator
            .comparingInt(RankRecord::getScore).reversed()
            .thenComparingLong(RankRecord::getPlayedAt)
            .thenComparing(RankRecord::getRecordId);
    private final String recordId, playerName, difficulty;
    private final int score;
    private final long playedAt;

    // 校验并固定一条页面成绩的记录 ID、姓名、分数、难度和时间；构造不等于保存。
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
    // 读取稳定记录 ID；保存重试与删除都依据它，而不依赖姓名或列表名次。
    public String getRecordId() { return recordId; }
    // 读取玩家姓名，只作为展示字段，不作为成绩身份。
    public String getPlayerName() { return playerName; }
    // 读取该局最终分数。
    public int getScore() { return score; }
    // 读取该局难度，供分类查询与上传使用。
    public String getDifficulty() { return difficulty; }
    // 读取该局毫秒时间戳，参与同分排序。
    public long getPlayedAt() { return playedAt; }
}
