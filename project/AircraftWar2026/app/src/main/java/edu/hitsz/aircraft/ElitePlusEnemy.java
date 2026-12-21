package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;


import edu.hitsz.strategy.*;

/**
 * eliteplus敌机
 * 移动方式：向下移动 + 左右移动
 * 射击：双排直射
 * 掉落："blood", "fire", "superfire", "bomb"
 */

// 职责：增强精英敌机：通过自身构造参数和射击策略形成区别；游戏循环按 AbstractAircraft 接口统一更新。
public class ElitePlusEnemy extends AbstractEnemy {

    // 初始化增强精英敌机的弹道与战斗属性。
    public ElitePlusEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootCycle = 30;

        // 精锐敌机：双排直射
        this.shootStrategy = new DoubleStraightShoot(20);

        setFreezeDurationMillis(3000);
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
