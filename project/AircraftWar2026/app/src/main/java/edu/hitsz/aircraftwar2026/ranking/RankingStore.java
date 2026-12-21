package edu.hitsz.aircraftwar2026.ranking;

import java.util.List;

/** UI 数据端口。所有方法在后台调用；异常表示失败，不能伪装为空榜或成功。 */
// 职责：页面侧存储端口：定义查询、添加、删除成绩；调用方将耗时操作放到后台执行。实际实现通过 RankingStores 获取。
public interface RankingStore {
    // 按难度查询；返回空列表表示没有记录，读失败应抛异常交给页面显示错误。
    List<RankRecord> getAllScores(String difficulty);
    // 保存同一 recordId 的重试应防重；布尔返回值表示本地保存结果。
    boolean addScore(RankRecord record);
    // 按稳定记录 ID 删除，不能用姓名、当前名次或 position 代替。
    boolean deleteScore(String recordId);
}
