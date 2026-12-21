package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.bullet.HeroBullet;
import edu.hitsz.bullet.EnemyBullet;

import java.util.LinkedList;
import java.util.List;

// 职责：环形射击策略：按角度分布生成子弹，用于需要向多个方向发射的飞机或强化效果。
public class RingShoot implements ShootStrategy {

    private int power = 30;
    private int bulletCount = 20;
    private boolean isHero = true;

    // 保存环形弹道所需的伤害、子弹数量及阵营配置。
    public RingShoot() {}

    // 保存环形弹道所需的伤害、子弹数量及阵营配置。
    public RingShoot(int power, int bulletCount, boolean isHero) {
        this.power = power;
        this.bulletCount = bulletCount;
        this.isHero = isHero;
    }

    // 以输入发射位置为基准，按本策略的弹道和阵营创建子弹列表，交给 GameCore 加入对应集合。
    @Override
    public List<BaseBullet> shoot(int locationX, int locationY) {
        List<BaseBullet> bullets = new LinkedList<>();

        double angleStep = 360.0 / bulletCount;
        int radius = 40;  // 发射半径

        for (int i = 0; i < bulletCount; i++) {
            double angle = Math.toRadians(i * angleStep);

            // 外围圆环向外发射，效果更好
            int startX = locationX + (int)(Math.cos(angle) * radius);
            int startY = locationY + (int)(Math.sin(angle) * radius);

            int speedX = (int) (Math.cos(angle) * 5);
            int speedY = (int) (Math.sin(angle) * 5);

            if (isHero) {
                bullets.add(new HeroBullet(startX, startY, speedX, speedY, power));
            } else {
                bullets.add(new EnemyBullet(startX, startY, speedX, speedY, power));
            }
        }
        return bullets;
    }
}