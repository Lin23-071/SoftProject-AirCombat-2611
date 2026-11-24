package edu.hitsz.observer;

/**
 * 敌机观察者接口
 * 所有敌机需要实现此接口，以响应炸弹/冰冻道具
 */
public interface EnemyObserver {

    /**
     * 炸弹道具生效时的反应
     */
    void onBomb();

    /**
     * 冰冻道具生效时的反应
     */
    void onFreeze();
}