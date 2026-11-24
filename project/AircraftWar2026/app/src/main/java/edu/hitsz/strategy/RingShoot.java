package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.bullet.HeroBullet;
import edu.hitsz.bullet.EnemyBullet;

import java.util.LinkedList;
import java.util.List;

public class RingShoot implements ShootStrategy {

    private int power = 30;
    private int bulletCount = 20;
    private boolean isHero = true;

    public RingShoot() {}

    public RingShoot(int power, int bulletCount, boolean isHero) {
        this.power = power;
        this.bulletCount = bulletCount;
        this.isHero = isHero;
    }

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