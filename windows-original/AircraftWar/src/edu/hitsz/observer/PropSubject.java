package edu.hitsz.observer;

/**
 * 道具被观察者接口
 * 炸弹和冰冻道具实现此接口
 */
public interface PropSubject {

    /**
     * 注册观察者（敌机生成时调用）
     */
    void addObserver(EnemyObserver observer);

    /**
     * 移除观察者（敌机死亡时调用）
     */
    void removeObserver(EnemyObserver observer);

    /**
     * 道具生效，通知所有敌机
     */
    void activateEffect();
}