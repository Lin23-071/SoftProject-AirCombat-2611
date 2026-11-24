package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.BossEnemy;

public class BossEnemyFactory implements EnemyFactory {
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度左右3，不向下，生命值500，得分500
        return new BossEnemy(locationX, locationY, 3, 0, 500, 500);
    }
}