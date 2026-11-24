package edu.hitsz.application;

import edu.hitsz.aircraft.*;
import edu.hitsz.factory.method_enemy.*;
import edu.hitsz.observer.EnemyObserver;
import edu.hitsz.prop.BaseProp;
import edu.hitsz.prop.BombProp;
import edu.hitsz.prop.FreezeProp;

public class EasyGame extends BaseGame {

    public EasyGame(String difficulty) {
        super(difficulty);
    }

    @Override
    protected void initDifficultyParams() {
        enemyMaxNumber = 3;
        enemySpawnCycle = 30;
        bossScoreThreshold = Integer.MAX_VALUE;  // 简单模式不生成 Boss
    }

    @Override
    protected void generateEnemy() {
        enemySpawnCounter++;
        if (enemySpawnCounter >= enemySpawnCycle) {
            enemySpawnCounter = 0;
            if (enemyAircrafts.size() < enemyMaxNumber) {
                double random = Math.random();
                int x = (int) (Math.random() * (Main.WINDOW_WIDTH - ImageManager.MOB_ENEMY_IMAGE.getWidth()));
                int y = (int) (Math.random() * Main.WINDOW_HEIGHT * 0.05);

                AbstractEnemy enemy;
                EnemyFactory factory;

                if (random < 0.4) {
                    factory = new MobEnemyFactory();
                } else if (random < 0.6) {
                    factory = new EliteEnemyFactory();
                } else if (random < 0.8) {
                    factory = new ElitePlusEnemyFactory();
                } else {
                    factory = new EliteProEnemyFactory();
                }

                enemy = factory.createEnemy(x, y);
                enemyAircrafts.add(enemy);

                // 将新敌机注册到观察者
                for (BaseProp prop : props) {
                    if (prop instanceof BombProp) {
                        ((BombProp) prop).addObserver((EnemyObserver) enemy);
                    } else if (prop instanceof FreezeProp) {
                        ((FreezeProp) prop).addObserver((EnemyObserver) enemy);
                    }
                }
            }
        }
    }

    @Override
    protected void generateBoss() {
        // 简单模式：不生成 Boss
    }
}