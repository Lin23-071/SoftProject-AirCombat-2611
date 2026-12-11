package edu.hitsz.aircraftwar2026.data;

import edu.hitsz.aircraftwar2026.ranking.RankRecord;
import edu.hitsz.aircraftwar2026.ranking.RankingStore;
import edu.hitsz.dao.PlayerScore;
import edu.hitsz.dao.ScoreDao;

import java.util.ArrayList;
import java.util.List;

/**
 * UI 数据端口与成绩 DAO 之间的适配层：RankRecord ↔ PlayerScore 互转。
 * 页面只认 RankingStore，数据层只认 ScoreDao，切换存储实现时两边都不用改。
 *
 * <p>所有方法由调用方在后台线程执行；异常直接向上抛，不伪装成空榜或成功。</p>
 *
 * @author Q（林巧）
 */
public final class RankingStoreAdapter implements RankingStore {

    private final ScoreDao dao;

    public RankingStoreAdapter(ScoreDao dao) {
        if (dao == null) throw new IllegalArgumentException("dao == null");
        this.dao = dao;
    }

    @Override
    public List<RankRecord> getAllScores(String difficulty) {
        List<PlayerScore> records = dao.getAllScores(difficulty);
        List<RankRecord> result = new ArrayList<>(records.size());
        for (PlayerScore score : records) {
            result.add(new RankRecord(
                    score.getRecordId(),
                    score.getPlayerName(),
                    score.getScore(),
                    score.getDifficulty(),
                    score.getPlayedAt()
            ));
        }
        // 显式按页面使用的口径排一次，两个存储实现即使各自排序也不影响 UI。
        result.sort(RankRecord.ORDER);
        return result;
    }

    @Override
    public boolean addScore(RankRecord record) {
        if (record == null) return false;
        return dao.addScore(new PlayerScore(
                record.getRecordId(),
                record.getPlayerName(),
                record.getScore(),
                record.getDifficulty(),
                record.getPlayedAt()
        ));
    }

    @Override
    public boolean deleteScore(String recordId) {
        return dao.deleteScore(recordId);
    }
}
