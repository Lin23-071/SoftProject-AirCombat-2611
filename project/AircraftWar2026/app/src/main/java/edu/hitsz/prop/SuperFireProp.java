package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;

/**
 * 超级火力道具
 * 效果：大幅提升英雄机火力（本次实验仅打印语句）
 *
 * @author 023
 */
// 职责：超级火力道具：与普通火力道具区分类型，GameCore 据此选择更强弹道及强化时长。
public class SuperFireProp extends BaseProp {

    // 初始化超级火力道具的位置与运动速度。
    public SuperFireProp(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }

    // 执行超级火力道具自身效果；具体限时弹道在 GameCore 中根据道具类型配置。
    @Override
    public void effect(HeroAircraft hero) {
        System.out.println("FirePlusSupply active!");
    }
}