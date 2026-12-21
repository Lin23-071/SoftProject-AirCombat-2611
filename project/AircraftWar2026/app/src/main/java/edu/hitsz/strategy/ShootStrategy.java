package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;

import java.util.List;

/**
 * 射击策略接口
 */
// 职责：射击策略接口：输入发射位置，返回本次产生的子弹列表。飞机可切换策略而不改射击调度。
public interface ShootStrategy {
    /**
     * 射击方法
     * @param locationX 发射点X坐标
     * @param locationY 发射点Y坐标
     * @return 子弹列表
     */
    List<BaseBullet> shoot(int locationX, int locationY);
}