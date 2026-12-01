package edu.hitsz.aircraft;

import edu.hitsz.strategy.*;
import edu.hitsz.basic.GameBounds;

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
        // 坐标是图片中心，左右各保留半个机身，适配手机场地宽度。
        int left = Math.min(Math.max(0, (getWidth() + 1) / 2), GameBounds.WIDTH / 2);
        int right = GameBounds.WIDTH - left;
        int nextX = getLocationX() + speedX;
        if (nextX <= left) speedX = Math.abs(speedX);
        else if (nextX >= right) speedX = -Math.abs(speedX);
        setLocation(Math.max(left, Math.min(nextX, right)), getLocationY());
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
