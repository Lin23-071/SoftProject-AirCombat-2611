package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.ElitePlusEnemy;

// 职责：增强精英敌机的具体工厂：按传入位置创建并配置敌机，GameCore 通过 EnemyFactory 统一调用。
public class ElitePlusEnemyFactory implements EnemyFactory {
    // 按指定坐标构造本工厂对应敌机，并设置初始速度、血量和击杀分值。
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度：向下5 + 左右2，生命值100，得分60
        return new ElitePlusEnemy(locationX, locationY, 2, 5, 60, 30);
    }
}