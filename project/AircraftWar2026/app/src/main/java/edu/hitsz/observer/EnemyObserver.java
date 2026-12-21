package edu.hitsz.observer;

/**
 * 敌机观察者接口
 * 所有敌机需要实现此接口，以响应炸弹/冰冻道具
 */
// 职责：观察者接口：敌机实现炸弹、冰冻事件响应，道具通过接口通知而不逐个依赖敌机子类。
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