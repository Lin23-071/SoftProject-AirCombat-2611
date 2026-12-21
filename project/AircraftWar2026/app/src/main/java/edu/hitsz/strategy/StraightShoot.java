package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.bullet.HeroBullet;
import edu.hitsz.bullet.EnemyBullet;

import java.util.Arrays;
import java.util.List;

// 职责：直射策略：按英雄或敌方身份选择子弹类型及上下方向，返回一发直线子弹。
public class StraightShoot implements ShootStrategy {

    private int power = 30;
    private boolean isHero = true;  // true=英雄机, false=敌机

    // 保存伤害和阵营参数；未传入的值使用字段默认值，发射时决定子弹类型和方向。
    public StraightShoot() {}

    // 保存伤害和阵营参数；未传入的值使用字段默认值，发射时决定子弹类型和方向。
    public StraightShoot(int power) {
        this.power = power;
    }

    // 保存伤害和阵营参数；未传入的值使用字段默认值，发射时决定子弹类型和方向。
    public StraightShoot(int power, boolean isHero) {
        this.power = power;
        this.isHero = isHero;
    }

    // 以输入发射位置为基准，按本策略的弹道和阵营创建子弹列表，交给 GameCore 加入对应集合。
    @Override
    public List<BaseBullet> shoot(int locationX, int locationY) {
        int speedY = isHero ? -10 : 10;  // 英雄向上，敌机向下

        if (isHero) {
            return Arrays.asList(new HeroBullet(locationX, locationY, 0, speedY, power));
        } else {
            return Arrays.asList(new EnemyBullet(locationX, locationY, 0, speedY, power));
        }
    }
}