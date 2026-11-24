package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.bullet.EnemyBullet;

import java.util.Arrays;
import java.util.List;

public class DoubleStraightShoot implements ShootStrategy {

    private int power = 20;

    public DoubleStraightShoot() {}

    public DoubleStraightShoot(int power) {
        this.power = power;
    }

    @Override
    public List<BaseBullet> shoot(int locationX, int locationY) {
        // 敌机专用：双排向下发射
        return Arrays.asList(
                new EnemyBullet(locationX - 10, locationY, 0, 10, power),
                new EnemyBullet(locationX + 10, locationY, 0, 10, power)
        );
    }
}