package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;


import edu.hitsz.strategy.*;

/**
 * elitepro敌机
 * 移动方式：向下移动 + 左右移动
 * 射击：散射
 * 掉落："blood", "fire", "superfire", "bomb", "freeze"
 */

public class EliteProEnemy extends AbstractEnemy {

    public EliteProEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootCycle = 25;

        // 王牌敌机：散射
        this.shootStrategy = new ScatterShoot(25,false);

        setFreezeDuration(300);  // 5秒
        setSpeedReduced(true);   // 减速模式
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
        if (Math.random() < 0.4) {
            String[] types = {"blood", "fire", "superfire", "bomb", "freeze"};
            return types[(int)(Math.random() * types.length)];
        }
        return null;
    }
}