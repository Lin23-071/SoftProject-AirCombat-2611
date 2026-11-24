package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.MobEnemy;

public class MobEnemyFactory implements EnemyFactory {
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度向下5，生命值30，得分10
        return new MobEnemy(locationX, locationY, 0, 5, 30, 10);
    }
}