package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;


import edu.hitsz.strategy.*;
import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.bullet.EnemyBullet;

import java.util.LinkedList;
import java.util.List;

/**
 * elite敌机
 * 移动方式：向下移动
 * 射击：直射单发
 * 掉落："blood", "fire", "superfire"
 */

public class EliteEnemy extends AbstractEnemy {

    /**
     * 构造方法
     * @param locationX 初始X坐标
     * @param locationY 初始Y坐标
     * @param speedX X方向速度
     * @param speedY Y方向速度
     * @param hp 生命值
     * @param score 击落得分
     */
    public EliteEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootCycle = 30;

        // elite：直射单发
        this.shootStrategy = new StraightShoot(20,false);
        setFreezeDurationMillis(4000);
    }

    @Override
    public void forward() {
        super.forward();

        if (locationY >= GameBounds.HEIGHT) {
            vanish();
        }

        if (this.getLocationX() <= 0 || this.getLocationX() >= 900) {
        }
    }


    @Override
    public String dropProp() {
        if (Math.random() < 0.3) {
            String[] types = {"blood", "fire", "superfire"};
            return types[(int)(Math.random() * types.length)];
        }
        return null;
    }
}
