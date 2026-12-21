package edu.hitsz.aircraft;

import edu.hitsz.strategy.*;
import edu.hitsz.basic.GameBounds;

/**
 * Boss敌机
 * 移动方式：悬浮左右移动（不向下）
 * 射击：环射子弹
 * 掉落：掉落三个道具
 */
// 职责：Boss 飞机的弹道、运动与掉落规则。何时出现、基础血量和音乐事件由 GameCore 决定。
public class BossEnemy extends AbstractEnemy {

    // 初始化 Boss 的运动、血量、击杀分值与弹道。
    public BossEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootCycle = 20;  // 周期个性化设置（每个敌机可能不同）

        //boss环射
        this.shootStrategy = new RingShoot(30, 20, false);
    }

    // 按本类的运动与边界规则推进；共同的冰冻限制由敌机基类处理。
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


    // 返回本类击毁后可能掉落的道具类型；GameCore 根据返回值调用道具工厂。
    @Override
    public String dropProp() {
        if (Math.random() < 1.0) {
            String[] types = {"blood", "fire", "superfire", "bomb", "freeze"};
            return types[(int) (Math.random() * types.length)];
        }
        return null;
    }
}
