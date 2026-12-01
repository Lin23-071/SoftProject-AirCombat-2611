package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;


import edu.hitsz.strategy.*;

/**
 * eliteplus敌机
 * 移动方式：向下移动 + 左右移动
 * 射击：双排直射
 * 掉落："blood", "fire", "superfire", "bomb"
 */

public class ElitePlusEnemy extends AbstractEnemy {

    public ElitePlusEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootCycle = 30;

        // 精锐敌机：双排直射
        this.shootStrategy = new DoubleStraightShoot(20);

        setFreezeDurationMillis(3000);
    }

    @Override
    public void forward() {
        super.forward();

        if (locationY >= GameBounds.HEIGHT) {
            vanish();
        }
    }

    @Override
    public String dropProp() {
        System.out.println("精锐敌机 dropProp() 被调用");
        // 30% 概率掉落道具
        if (Math.random() < 0.3) {
            String[] types = {"blood", "fire", "superfire", "bomb"};
            return types[(int)(Math.random() * types.length)];
        }
        System.out.println("精锐敌机未掉落");
        return null;
    }
}
