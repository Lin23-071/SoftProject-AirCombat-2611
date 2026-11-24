package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;

public interface EnemyFactory {
    AbstractEnemy createEnemy(int locationX, int locationY);
}