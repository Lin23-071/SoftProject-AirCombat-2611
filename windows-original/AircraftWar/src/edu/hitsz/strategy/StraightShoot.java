package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.bullet.HeroBullet;
import edu.hitsz.bullet.EnemyBullet;

import java.util.Arrays;
import java.util.List;

public class StraightShoot implements ShootStrategy {

    private int power = 30;
    private boolean isHero = true;  // true=英雄机, false=敌机

    public StraightShoot() {}

    public StraightShoot(int power) {
        this.power = power;
    }

    public StraightShoot(int power, boolean isHero) {
        this.power = power;
        this.isHero = isHero;
    }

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