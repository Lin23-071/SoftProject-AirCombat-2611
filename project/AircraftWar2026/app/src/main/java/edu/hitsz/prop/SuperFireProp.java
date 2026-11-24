package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;

/**
 * 超级火力道具
 * 效果：大幅提升英雄机火力（本次实验仅打印语句）
 *
 * @author 023
 */
public class SuperFireProp extends BaseProp {

    public SuperFireProp(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }

    @Override
    public void effect(HeroAircraft hero) {
        System.out.println("FirePlusSupply active!");
    }
}