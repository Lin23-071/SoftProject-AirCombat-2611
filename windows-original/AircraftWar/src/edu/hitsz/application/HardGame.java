package edu.hitsz.application;

import edu.hitsz.aircraft.*;
import edu.hitsz.factory.method_enemy.*;
import edu.hitsz.observer.EnemyObserver;
import edu.hitsz.prop.BaseProp;
import edu.hitsz.prop.BombProp;
import edu.hitsz.prop.FreezeProp;

public class HardGame extends BaseGame {

    private int bossSpawnCount = 0;  // 用于 Boss 血量递增

    public HardGame(String difficulty) {
        super(difficulty);
    }

    @Override
    protected void initDifficultyParams() {
        enemyMaxNumber = 8;
        enemySpawnCycle = 15;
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
        if (!bossSpawned && score >= bossScoreThreshold) {
            AudioManager.getInstance().stopBgm();
            AudioManager.getInstance().playBossBgm();

            // 困难模式：每次 Boss 血量递增 100
            int bossHp = 200 + bossSpawnCount * 100;
            int bossX = Main.WINDOW_WIDTH / 2;
            int bossY = 100;
            BossEnemy boss = new BossEnemy(bossX, bossY, 3, 0, bossHp, 500);
            enemyAircrafts.add(boss);
            bossSpawned = true;
            bossSpawnCount++;
            System.out.println("Boss 出现！血量: " + bossHp);
        }
    }

    @Override
    protected void updateDifficultyProgression() {
        // 困难模式难度递进：每 1000 分减少敌人生成周期
        if (score >= 1000) {
            int newCycle = Math.max(8, (int)enemySpawnCycle - 1);
            if (newCycle != enemySpawnCycle) {
                enemySpawnCycle = newCycle;
                System.out.println("难度提升！敌人生成周期: " + enemySpawnCycle);
            }
        }
    }
}