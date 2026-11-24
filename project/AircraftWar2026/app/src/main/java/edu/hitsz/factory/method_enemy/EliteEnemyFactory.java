package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.EliteEnemy;

public class EliteEnemyFactory implements EnemyFactory {
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度向下5，生命值60，得分30
        return new EliteEnemy(locationX, locationY, 0, 6, 50, 20);
    }
}