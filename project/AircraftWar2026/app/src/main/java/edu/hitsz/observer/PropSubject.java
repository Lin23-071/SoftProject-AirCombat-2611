package edu.hitsz.observer;

/**
 * 道具被观察者接口
 * 炸弹和冰冻道具实现此接口
 */
// 职责：道具主题接口：负责注册、移除观察者和广播效果，对应炸弹、冰冻道具的共同通知流程。
public interface PropSubject {

    /**
     * 注册观察者（当前 GameCore 在拾取道具时登记有效敌机）
     */
    void addObserver(EnemyObserver observer);

    /**
     * 移除不再接收该道具通知的观察者（接口能力，当前主流程未逐个调用）
     */
    void removeObserver(EnemyObserver observer);

    /**
     * 道具生效，通知所有敌机
     */
    void activateEffect();
}