package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.ElitePlusEnemy;

public class ElitePlusEnemyFactory implements EnemyFactory {
    @Override
    public AbstractEnemy createEnemy(int locationX, int locationY) {
        // 速度：向下5 + 左右2，生命值100，得分60
        return new ElitePlusEnemy(locationX, locationY, 2, 5, 60, 30);
    }
}