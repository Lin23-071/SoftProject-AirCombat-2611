package edu.hitsz.bullet;

import edu.hitsz.basic.GameBounds;


import edu.hitsz.basic.AbstractFlyingObject;

/**
 * 子弹基类
 * @author hitsz
 */
// 职责：子弹基类：在飞行物的位置、速度之外增加伤害值，并负责移动后的出界失效。
public abstract class BaseBullet extends AbstractFlyingObject {

    private int power = 0;

    // 初始化子弹位置、速度和伤害值，碰撞后由 GameCore 读取伤害。
    public BaseBullet(int locationX, int locationY, int speedX, int speedY, int power) {
        super(locationX, locationY, speedX, speedY);
        this.power = power;
    }

    // 执行位移并判断是否越过场地边界，越界后标记失效等待清理。
    @Override
    public void forward() {
        super.forward();

        // 判定 x 轴出界
        if (locationX <= 0 || locationX >= GameBounds.WIDTH) {
            vanish();
        }

        // 判定 y 轴出界
        if (speedY > 0 && locationY >= GameBounds.HEIGHT ) {
            // 向下飞行出界
            vanish();
        }else if (locationY <= 0){
            // 向上飞行出界
            vanish();
        }
    }

    // 读取命中时扣除的血量数值。
    public int getPower() {
        return power;
    }
}
