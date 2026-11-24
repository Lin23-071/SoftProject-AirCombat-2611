package edu.hitsz.application;

import edu.hitsz.aircraft.*;
import edu.hitsz.factory.method_enemy.*;
import edu.hitsz.observer.EnemyObserver;
import edu.hitsz.prop.BaseProp;
import edu.hitsz.prop.BombProp;
import edu.hitsz.prop.FreezeProp;

public class NormalGame extends BaseGame {

    public NormalGame(String difficulty) {
        super(difficulty);
    }

    @Override
    protected void initDifficultyParams() {
        enemyMaxNumber = 5;
        enemySpawnCycle = 20;
        bossScoreThreshold = 500;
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
        if (!bossSpawned && score >= bossScoreThreshold) {
            AudioManager.getInstance().stopBgm();
            AudioManager.getInstance().playBossBgm();

            int bossX = Main.WINDOW_WIDTH / 2;
            int bossY = 100;
            BossEnemy boss = new BossEnemy(bossX, bossY, 3, 0, 200, 500);
            enemyAircrafts.add(boss);
            bossSpawned = true;
            System.out.println("Boss 出现！");
        }
    }
}