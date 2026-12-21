package edu.hitsz.dao;

import java.util.List;

/**
 * 成绩存储统一接口。文件版与 SQLite 版都实现它，切换存储实现时展示层不用改。
 *
 * <p>所有方法由调用方在后台线程执行；主线程只负责用返回结果显示控件。</p>
 *
 * @author Q（林巧）
 */
// 职责：数据层存储接口：查询、添加、删除成绩。文件版与 SQLite 版遵守同一契约，页面不直接拼 SQL 或读文件。
public interface ScoreDao {

    /**
     * 保存一局成绩。同一 recordId 重试不新增第二条，已存在可视为已保存；
     * 写入失败不能假报成功。
     *
     * @return 保存成功或记录已存在返回 true，失败返回 false
     */
    boolean addScore(PlayerScore record);

    /**
     * 查询指定难度的全部成绩，按 score 降序、playedAt 升序、recordId 升序排好。
     * 无记录返回空列表；读取失败要反馈错误，不能伪装成空榜。
     *
     * @param difficulty easy / normal / hard
     * @return 非 null 的已排序列表
     */
    List<PlayerScore> getAllScores(String difficulty);

    /**
     * 按记录 ID 删除一局成绩。不传 position、名次或姓名作为删除标识。
     *
     * @return 删除成功返回 true
     */
    boolean deleteScore(String recordId);
}
