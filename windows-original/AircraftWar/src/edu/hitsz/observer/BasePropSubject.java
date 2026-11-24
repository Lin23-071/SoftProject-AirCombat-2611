package edu.hitsz.observer;

import java.util.ArrayList;
import java.util.List;

/**
 * 道具被观察者抽象基类
 * 提供观察者管理的默认实现
 */
public abstract class BasePropSubject implements PropSubject {

    protected List<EnemyObserver> observers = new ArrayList<>();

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

    /**
     * 通知所有观察者炸弹生效
     */
    protected void notifyBomb() {
        for (EnemyObserver observer : observers) {
            observer.onBomb();
        }
    }

    /**
     * 通知所有观察者冰冻生效
     */
    protected void notifyFreeze() {
        for (EnemyObserver observer : observers) {
            observer.onFreeze();
        }
    }
}