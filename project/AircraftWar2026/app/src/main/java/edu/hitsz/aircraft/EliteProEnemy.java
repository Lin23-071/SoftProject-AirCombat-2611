package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;


import edu.hitsz.strategy.*;

/**
 * elitepro敌机
 * 移动方式：向下移动 + 左右移动
 * 射击：散射
 * 掉落："blood", "fire", "superfire", "bomb", "freeze"
 */

// 职责：王牌敌机：配置特殊战斗属性及冰冻行为；炸弹扣血等共同事件在 AbstractEnemy 中处理。
public class EliteProEnemy extends AbstractEnemy {

    // 初始化王牌敌机，并配置其特殊冰冻限制和弹道。
    public EliteProEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootCycle = 25;

        // 王牌敌机：散射
        this.shootStrategy = new ScatterShoot(25,false);

        setFreezeDurationMillis(5000);
        setFreezeSlowsMovement(true);
    }

    // 按本类的运动与边界规则推进；共同的冰冻限制由敌机基类处理。
    @Override
    public void forward() {
        super.forward();

        if (locationY >= GameBounds.HEIGHT) {
            vanish();
        }
    }

    // 返回本类击毁后可能掉落的道具类型；GameCore 根据返回值调用道具工厂。
    @Override
    public String dropProp() {
        if (Math.random() < 0.4) {
            String[] types = {"blood", "fire", "superfire", "bomb", "freeze"};
            return types[(int)(Math.random() * types.length)];
        }
        return null;
    }
}
