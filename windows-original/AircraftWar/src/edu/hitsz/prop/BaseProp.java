package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.basic.AbstractFlyingObject;

/**
 * 道具抽象父类
 * 所有道具的基类，提取道具的公共特征
 *
 * 包含 5 种子类：
 * - BloodProp: 加血道具
 * - FireProp: 火力道具
 * - SuperFireProp: 超级火力道具
 * - BombProp: 炸弹道具
 * - FreezeProp: 冰冻道具
 *
 * @author 023
 */
public abstract class BaseProp extends AbstractFlyingObject {

    /**
     * 构造方法
     * @param locationX 初始 X 坐标
     * @param locationY 初始 Y 坐标
     * @param speedX X 方向速度
     * @param speedY Y 方向速度
     */
    public BaseProp(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }

    /**
     * 道具效果（抽象方法，由子类实现）
     * 英雄机拾取道具时调用
     *
     * @param hero 英雄机对象
     */
    public abstract void effect(HeroAircraft hero);
}