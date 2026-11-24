package edu.hitsz.aircraft;

import edu.hitsz.strategy.*;

/**
 * Boss敌机
 * 移动方式：悬浮左右移动（不向下）
 * 射击：环射子弹
 * 掉落：掉落三个道具
 */
public class BossEnemy extends AbstractEnemy {

    public BossEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootCycle = 20;  // 周期个性化设置（每个敌机可能不同）

        //boss环射
        this.shootStrategy = new RingShoot(30, 20, false);
    }

    @Override
    public void forward() {
        // Boss 只左右-不向下
        this.setLocation(
                this.getLocationX() + speedX,
                this.getLocationY()
        );

        if (this.getLocationX() <= 100 || this.getLocationX() >= 800) {
            speedX = -speedX;
        }
    }


    @Override
    public String dropProp() {
        if (Math.random() < 1.0) {
            String[] types = {"blood", "fire", "superfire", "bomb", "freeze"};
            return types[(int) (Math.random() * types.length)];
        }
        return null;
    }
}