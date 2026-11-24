package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;

/**
 * 加血道具
 * 效果：恢复英雄机血量（不超过最大血量）
 *
 * @author 023
 */
public class BloodProp extends BaseProp {

    // 加血量
    private static final int HEAL_AMOUNT = 30;

    public BloodProp(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }

    @Override
    public void effect(HeroAircraft hero) {
        // 恢复血量（不超过最大血量）
        hero.increaseHp(HEAL_AMOUNT);
        System.out.println("加血道具生效！恢复 " + HEAL_AMOUNT + " 点生命值，当前生命值：" + hero.getHp());
    }
}