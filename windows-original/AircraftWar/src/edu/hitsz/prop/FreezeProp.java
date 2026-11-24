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
public class FreezeProp extends BaseProp implements PropSubject {

    // 观察者列表
    private List<EnemyObserver> observers = new ArrayList<>();

    public FreezeProp(int locationX, int locationY, int speedX, int speedY) {
        super(locationX, locationY, speedX, speedY);
    }

    @Override
    public void addObserver(EnemyObserver observer) {
        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    @Override
    public void removeObserver(EnemyObserver observer) {
        observers.remove(observer);
    }

    @Override
    public void activateEffect() {
        for (EnemyObserver observer : observers) {
            observer.onFreeze();
        }
    }

    @Override
    public void effect(HeroAircraft hero) {
        activateEffect();
        System.out.println("FreezeProp active! 冰冻道具生效，所有敌机被冻结3秒！");
    }
}