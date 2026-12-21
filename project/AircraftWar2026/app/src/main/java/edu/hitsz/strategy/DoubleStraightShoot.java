package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.bullet.EnemyBullet;

import java.util.Arrays;
import java.util.List;

// 职责：双直射策略：一次生成两路子弹；只描述弹道，不负责射击周期或把子弹加入游戏集合。
public class DoubleStraightShoot implements ShootStrategy {

    private int power = 20;

    // 设置敌机双路弹道的伤害；本策略固定生成敌方子弹，发射位置在 shoot 调用时传入。
    public DoubleStraightShoot() {}

    // 设置敌机双路弹道的伤害；本策略固定生成敌方子弹，发射位置在 shoot 调用时传入。
    public DoubleStraightShoot(int power) {
        this.power = power;
    }

    // 以输入发射位置为基准，按本策略的弹道和阵营创建子弹列表，交给 GameCore 加入对应集合。
    @Override
    public List<BaseBullet> shoot(int locationX, int locationY) {
        // 敌机专用：双排向下发射
        return Arrays.asList(
                new EnemyBullet(locationX - 10, locationY, 0, 10, power),
                new EnemyBullet(locationX + 10, locationY, 0, 10, power)
        );
    }
}