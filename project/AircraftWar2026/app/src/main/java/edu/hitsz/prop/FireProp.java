package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;

/**
 * 火力道具
 * 效果：提升英雄机火力（本次实验仅打印语句）
 *
 * @author 023
 */
// 职责：火力道具：提供拾取效果入口；当前限时弹道强化由 GameCore 配合 HeroAircraft.activatePowerUp 管理。
public class FireProp extends BaseProp {

    // 初始化火力道具的位置与运动速度。
    public FireProp(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }

    // 执行火力道具自身效果；当前限时射击策略与恢复计时由 GameCore 和 HeroAircraft 配合管理。
    @Override
    public void effect(HeroAircraft hero) {
        System.out.println("FireSupply active!");
    }
}