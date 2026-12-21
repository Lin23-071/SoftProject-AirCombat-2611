package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.EliteEnemy;

// 职责：精英敌机的具体工厂：按传入位置创建并配置敌机，GameCore 通过 EnemyFactory 统一调用。
public class EliteEnemyFactory implements EnemyFactory {
    // 按指定坐标构造本工厂对应敌机，并设置初始速度、血量和击杀分值。
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度向下5，生命值60，得分30
        return new EliteEnemy(locationX, locationY, 0, 6, 50, 20);
    }
}