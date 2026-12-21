package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.EliteProEnemy;

// 职责：王牌敌机的具体工厂：按传入位置创建并配置敌机，GameCore 通过 EnemyFactory 统一调用。
public class EliteProEnemyFactory implements EnemyFactory {
    // 按指定坐标构造本工厂对应敌机，并设置初始速度、血量和击杀分值。
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度：向下5 + 左右3，生命值150，得分100
        return new EliteProEnemy(locationX, locationY, 3, 6, 80, 50);
    }
}