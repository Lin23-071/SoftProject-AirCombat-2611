package edu.hitsz.factory.method_enemy;

import edu.hitsz.aircraft.AbstractEnemy;

// 职责：敌机工厂接口：约定按生成位置创建敌机，具体工厂负责类型及初始属性。
public interface EnemyFactory {
    AbstractEnemy createEnemy(int locationX, int locationY);
}