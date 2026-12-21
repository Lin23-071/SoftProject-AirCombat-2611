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
// 职责：页面与数据层之间的适配器：把 RankRecord 与 PlayerScore 相互转换，委托 ScoreDao 真正读写；异常交给调用方显示失败。
public final class RankingStoreAdapter implements RankingStore {

    private final ScoreDao dao;

    // 接入实际 ScoreDao；页面访问 RankingStore 时由本类完成对象转换与转发。
    public RankingStoreAdapter(ScoreDao dao) {
        if (dao == null) throw new IllegalArgumentException("dao == null");
        this.dao = dao;
    }

    // 委托 DAO 查询，将 PlayerScore 转成页面 RankRecord 后按页面排序返回。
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

    // 把页面 RankRecord 转为 PlayerScore，再委托 DAO 持久化。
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

    // 原样传递记录 ID 给 DAO，页面不需要知道 SQL 或文件实现。
    @Override
    public boolean deleteScore(String recordId) {
        return dao.deleteScore(recordId);
    }
}
