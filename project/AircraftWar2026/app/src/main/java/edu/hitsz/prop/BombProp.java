package edu.hitsz.prop;

import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.observer.EnemyObserver;
import edu.hitsz.observer.PropSubject;


import java.util.ArrayList;
import java.util.List;

/**
 * 炸弹道具
 * 继承 BaseProp 保持道具统一管理，同时实现观察者功能
 */
// 职责：炸弹道具：作为观察者模式中的主题，把炸弹事件通知当前登记的敌机；具体抗性由敌机决定。
public class BombProp extends BaseProp implements PropSubject {

    // 观察者列表
    private List<EnemyObserver> observers = new ArrayList<>();

    // 初始化炸弹道具的位置与运动速度，准备拾取时广播效果。
    public BombProp(int locationX, int locationY, int speedX, int speedY) {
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
            observer.onBomb();
        }
    }

    // 拾取后触发观察者通知；道具失效与集合清理由 GameCore 负责。
    @Override
    public void effect(HeroAircraft hero) {
        activateEffect();
        
        System.out.println("BombProp active! 炸弹爆炸，所有敌机受到伤害！");
    }
}