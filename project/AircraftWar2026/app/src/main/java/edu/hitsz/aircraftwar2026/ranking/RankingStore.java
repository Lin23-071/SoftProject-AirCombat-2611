package edu.hitsz.aircraftwar2026.ranking;

import java.util.List;

/** UI 数据端口。所有方法在后台调用；异常表示失败，不能伪装为空榜或成功。 */
public interface RankingStore {
    List<RankRecord> getAllScores(String difficulty);
    boolean addScore(RankRecord record);
    boolean deleteScore(String recordId);
}
