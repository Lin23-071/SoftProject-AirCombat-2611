package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.bullet.HeroBullet;
import edu.hitsz.bullet.EnemyBullet;

import java.util.Arrays;
import java.util.List;

// 职责：散射策略：一次生成方向不同的子弹；伤害和阵营由构造参数决定。
public class ScatterShoot implements ShootStrategy {

    private int power = 30;
    private boolean isHero = true;

    // 保存散射弹道使用的伤害及阵营参数。
    public ScatterShoot() {}

    // 保存散射弹道使用的伤害及阵营参数。
    public ScatterShoot(int power, boolean isHero) {
        this.power = power;
        this.isHero = isHero;
    }

    // 以输入发射位置为基准，按本策略的弹道和阵营创建子弹列表，交给 GameCore 加入对应集合。
    @Override
    public List<BaseBullet> shoot(int locationX, int locationY) {
        int direction = isHero ? -10 : 10;

        if (isHero) {
            return Arrays.asList(
                    new HeroBullet(locationX - 15, locationY, -5, direction, power),
                    new HeroBullet(locationX, locationY, 0, direction, power),
                    new HeroBullet(locationX + 15, locationY, 5, direction, power)
            );
        } else {
            return Arrays.asList(
                    new EnemyBullet(locationX - 15, locationY, -5, direction, power),
                    new EnemyBullet(locationX, locationY, 0, direction, power),
                    new EnemyBullet(locationX + 15, locationY, 5, direction, power)
            );
        }
    }
}