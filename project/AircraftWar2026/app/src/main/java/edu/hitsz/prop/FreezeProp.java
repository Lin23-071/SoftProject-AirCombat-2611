package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.observer.EnemyObserver;
import edu.hitsz.observer.PropSubject;

import java.util.ArrayList;
import java.util.List;

/**
 * 冰冻道具
 * 继承 BaseProp 保持道具统一管理，同时实现观察者功能
 */
// 职责：冰冻道具：通知登记的敌机执行 onFreeze，持续时间和移动限制由敌机及游戏时间更新管理。
public class FreezeProp extends BaseProp implements PropSubject {

    // 观察者列表
    private List<EnemyObserver> observers = new ArrayList<>();

    // 初始化冰冻道具的位置与运动速度，准备拾取时广播效果。
    public FreezeProp(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }

    // 登记这次道具效果要通知的敌机，GameCore 在拾取时收集当前有效敌机。
    @Override
    public void addObserver(EnemyObserver observer) {
        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    // 移除不再需要接收本道具通知的观察者。
    @Override
    public void removeObserver(EnemyObserver observer) {
        observers.remove(observer);
    }

    // 遍历观察者并发出对应道具事件，敌机自行决定受影响方式或免疫。
    @Override
    public void activateEffect() {
        for (EnemyObserver observer : observers) {
            observer.onFreeze();
        }
    }

    // 拾取后触发观察者通知；道具失效与集合清理由 GameCore 负责。
    @Override
    public void effect(HeroAircraft hero) {
        activateEffect();
        System.out.println("FreezeProp active! 冰冻道具生效，所有敌机被冻结3秒！");
    }
}