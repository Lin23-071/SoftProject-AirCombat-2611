package edu.hitsz.application;

import edu.hitsz.aircraft.AbstractAircraft;
import edu.hitsz.aircraft.AbstractEnemy;
import edu.hitsz.aircraft.BossEnemy;
import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.basic.AbstractFlyingObject;
import edu.hitsz.basic.GameBounds;
import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.factory.method_enemy.*;
import edu.hitsz.prop.BaseProp;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

/**
 * 游戏核心逻辑（BaseGame 的 Android 版，纯 Java，无 Swing / 无绘制）。
 *
 * 流水线与 Windows 版 BaseGame.action() 逐字对应：
 *   generateEnemy → generateBoss → shoot → move → crash → postProcess → checkResult
 * 去掉了：JPanel.paint、Timer、JOptionPane 存档弹窗、AudioManager（实验三/四再接）。
 * 绘制层（MySurfaceView）只读这里的 enemyAircrafts / heroBullets / enemyBullets / score。
 */
public class GameCore {

    public final HeroAircraft heroAircraft;
    public final List<AbstractAircraft> enemyAircrafts = new LinkedList<>();
    public final List<BaseBullet> heroBullets = new LinkedList<>();
    public final List<BaseBullet> enemyBullets = new LinkedList<>();
    public final List<BaseProp> props = new LinkedList<>();

    public int score = 0;
    public boolean gameOver = false;
    public final String difficulty;

    private int enemyMaxNumber = 5;
    private int enemySpawnCycle = 20;
    private int enemySpawnCounter = 0;
    private int bossScoreThreshold = 500;
    private boolean bossSpawned = false;
    private int bossSpawnCount = 0;

    public GameCore(String difficulty) {
        this.difficulty = difficulty;
        initDifficultyParams();
        this.heroAircraft = new HeroAircraft();
    }

    private void initDifficultyParams() {
        switch (difficulty) {
            case "easy":
                enemyMaxNumber = 3;
                enemySpawnCycle = 30;
                bossScoreThreshold = Integer.MAX_VALUE;
                break;
            case "hard":
                enemyMaxNumber = 8;
                enemySpawnCycle = 15;
                bossScoreThreshold = 500;
                break;
            default:
                enemyMaxNumber = 5;
                enemySpawnCycle = 20;
                bossScoreThreshold = 500;
        }
    }

    /** 对应 BaseGame.action() 的一次 tick，由 SurfaceView 绘制线程调用。 */
    public void step() {
        if (gameOver) return;
        generateEnemy();
        generateBoss();
        shootAction();
        bulletsMoveAction();
        propsMoveAction();
        aircraftsMoveAction();
        crashCheckAction();
        postProcessAction();
        checkResultAction();
        updateDifficultyProgression();
    }

    private void generateEnemy() {
        enemySpawnCounter++;
        if (enemySpawnCounter < enemySpawnCycle) return;
        enemySpawnCounter = 0;
        if (enemyAircrafts.size() >= enemyMaxNumber) return;

        double random = Math.random();
        int x = (int) (Math.random() * GameBounds.WIDTH);
        int y = (int) (Math.random() * GameBounds.HEIGHT * 0.05);
        EnemyFactory factory;
        if (random < 0.4) factory = new MobEnemyFactory();
        else if (random < 0.6) factory = new EliteEnemyFactory();
        else if (random < 0.8) factory = new ElitePlusEnemyFactory();
        else factory = new EliteProEnemyFactory();
        enemyAircrafts.add(factory.createEnemy(x, y));
    }

    private void generateBoss() {
        if (bossSpawned || score < bossScoreThreshold) return;
        int bossHp = 200 + bossSpawnCount * 100;
        int bossX = GameBounds.WIDTH / 2;
        enemyAircrafts.add(new BossEnemy(bossX, 100, 3, 0, bossHp, 500));
        bossSpawned = true;
        bossSpawnCount++;
    }

    private void shootAction() {
        List<BaseBullet> shots = heroAircraft.shoot();
        if (shots != null && !shots.isEmpty()) heroBullets.addAll(shots);
        for (AbstractAircraft enemy : enemyAircrafts) {
            List<BaseBullet> bullets = enemy.shoot();
            if (bullets != null && !bullets.isEmpty()) enemyBullets.addAll(bullets);
        }
    }

    private void bulletsMoveAction() {
        for (BaseBullet b : heroBullets) b.forward();
        for (BaseBullet b : enemyBullets) b.forward();
    }

    private void propsMoveAction() {
        for (BaseProp p : props) p.forward();
    }

    private void aircraftsMoveAction() {
        for (AbstractAircraft e : enemyAircrafts) e.forward();
    }

    /** 碰撞与计分：与原版 crashCheckAction 核心一致（道具掉落暂留到实验三）。 */
    private void crashCheckAction() {
        for (BaseBullet bullet : enemyBullets) {
            if (bullet.notValid()) continue;
            if (heroAircraft.crash(bullet)) {
                heroAircraft.decreaseHp(bullet.getPower());
                bullet.vanish();
            }
        }
        for (BaseBullet bullet : heroBullets) {
            if (bullet.notValid()) continue;
            for (AbstractAircraft enemy : enemyAircrafts) {
                if (enemy.notValid()) continue;
                if (enemy.crash(bullet)) {
                    enemy.decreaseHp(bullet.getPower());
                    bullet.vanish();
                    if (enemy.notValid() && enemy instanceof AbstractEnemy) {
                        score += ((AbstractEnemy) enemy).getScore();
                    }
                    break;
                }
            }
        }
        for (AbstractAircraft enemy : enemyAircrafts) {
            if (!enemy.notValid() && enemy.crash(heroAircraft)) {
                enemy.vanish();
                heroAircraft.decreaseHp(Integer.MAX_VALUE);
                break;
            }
        }
    }

    public void moveHeroTo(float x, float y) {
        if (gameOver) return;
        int halfWidth = (heroAircraft.getWidth() + 1) / 2;
        int halfHeight = (heroAircraft.getHeight() + 1) / 2;
        heroAircraft.setLocation(
                Math.max(halfWidth, Math.min(x, GameBounds.WIDTH - halfWidth)),
                Math.max(halfHeight, Math.min(y, GameBounds.HEIGHT - halfHeight)));
    }

    private void postProcessAction() {
        enemyBullets.removeIf(AbstractFlyingObject::notValid);
        heroBullets.removeIf(AbstractFlyingObject::notValid);
        enemyAircrafts.removeIf(AbstractFlyingObject::notValid);
        props.removeIf(AbstractFlyingObject::notValid);
    }

    private void checkResultAction() {
        if (heroAircraft.getHp() <= 0) gameOver = true;
    }

    private void updateDifficultyProgression() {
        if ("hard".equals(difficulty) && score >= 1000) {
            enemySpawnCycle = Math.max(8, enemySpawnCycle - 1);
        }
    }
}
