package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.EliteProEnemy;

public class EliteProEnemyFactory implements EnemyFactory {
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度：向下5 + 左右3，生命值150，得分100
        return new EliteProEnemy(locationX, locationY, 3, 6, 80, 50);
    }
}