package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.MobEnemy;

// 职责：普通敌机的具体工厂：按传入位置创建并配置敌机，GameCore 通过 EnemyFactory 统一调用。
public class MobEnemyFactory implements EnemyFactory {
    // 按指定坐标构造本工厂对应敌机，并设置初始速度、血量和击杀分值。
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度向下5，生命值30，得分10
        return new MobEnemy(locationX, locationY, 0, 5, 30, 10);
    }
}