package edu.hitsz.strategy;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.bullet.HeroBullet;
import edu.hitsz.bullet.EnemyBullet;

import java.util.Arrays;
import java.util.List;

public class ScatterShoot implements ShootStrategy {

    private int power = 30;
    private boolean isHero = true;

    public ScatterShoot() {}

    public ScatterShoot(int power, boolean isHero) {
        this.power = power;
        this.isHero = isHero;
    }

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