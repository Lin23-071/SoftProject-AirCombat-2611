package edu.hitsz.dao;

import java.util.List;

/**
 * 得分数据访问对象接口
 * @author hitsz
 */
public interface ScoreDao {

    /**
     * 添加得分记录
     * @param score 得分记录对象
     * @param difficulty 游戏难度（easy/normal/hard）
     */
    void addScore(PlayerScore score, String difficulty);

    /**
     * 获取所有得分记录（按得分降序排序）
     * @param difficulty 游戏难度（easy/normal/hard）
     * @return 得分记录列表
     */
    List<PlayerScore> getAllScores(String difficulty);

    /**
     * 删除指定位置的得分记录
     * @param index 记录位置（0-based）
     * @param difficulty 游戏难度（easy/normal/hard）
     */
    void deleteScore(int index, String difficulty);
}