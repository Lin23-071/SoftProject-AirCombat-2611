package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;

import java.util.List;

/**
 * 射击策略接口
 */
public interface ShootStrategy {
    /**
     * 射击方法
     * @param locationX 发射点X坐标
     * @param locationY 发射点Y坐标
     * @return 子弹列表
     */
    List<BaseBullet> shoot(int locationX, int locationY);
}