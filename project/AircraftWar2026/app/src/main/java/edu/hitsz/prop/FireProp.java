package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;

/**
 * 火力道具
 * 效果：提升英雄机火力（本次实验仅打印语句）
 *
 * @author 023
 */
public class FireProp extends BaseProp {

    public FireProp(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }

    @Override
    public void effect(HeroAircraft hero) {
        System.out.println("FireSupply active!");
    }
}