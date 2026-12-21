package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.BossEnemy;

// 职责：Boss的具体工厂：按传入位置创建并配置敌机，GameCore 通过 EnemyFactory 统一调用。
public class BossEnemyFactory implements EnemyFactory {
    // 按指定坐标构造本工厂对应敌机，并设置初始速度、血量和击杀分值。
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度左右3，不向下，生命值500，得分500
        return new BossEnemy(locationX, locationY, 3, 0, 500, 500);
    }
}