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
import edu.hitsz.prop.BombProp;
import edu.hitsz.prop.FireProp;
import edu.hitsz.prop.SuperFireProp;
import edu.hitsz.factory.simple_prop.PropFactory;
import edu.hitsz.observer.EnemyObserver;
import edu.hitsz.observer.PropSubject;
import edu.hitsz.strategy.ScatterShoot;
import edu.hitsz.strategy.RingShoot;
import edu.hitsz.aircraftwar2026.music.AudioCue;
import edu.hitsz.aircraftwar2026.music.AudioSink;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

/**
 * 游戏核心逻辑（BaseGame 的 Android 版，纯 Java，无 Swing / 无绘制）。
 *
 * 流水线沿用 Windows 版 BaseGame.action() 的结构：
 *   generateEnemy → generateBoss → shoot → move → crash → postProcess → checkResult
 * 去掉 Swing 绘制、定时器和弹窗；音频只发事件，Android API 留给 music 包。
 * 绘制层（MySurfaceView）只读这里的 enemyAircrafts / heroBullets / enemyBullets / score。
 */
public class GameCore {
    public static final int STEP_MILLIS = 40;
    private static final int BOSS_BASE_HP = 500;

    public final HeroAircraft heroAircraft;
    public final List<AbstractAircraft> enemyAircrafts = new LinkedList<>();
    public final List<BaseBullet> heroBullets = new LinkedList<>();
    public final List<BaseBullet> enemyBullets = new LinkedList<>();
    public final List<BaseProp> props = new LinkedList<>();

    public int score = 0;
    public boolean gameOver = false;
    public final String difficulty;

    /** 可选音频事件接收端；未接时游戏逻辑照常运行（单测无需 Android 环境）。 */
    private AudioSink audioSink;

    public void setAudioSink(AudioSink sink) {
        this.audioSink = sink;
    }

    private void emit(AudioCue cue) {
        if (audioSink != null) audioSink.cue(cue);
    }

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
        heroAircraft.updatePowerUp(STEP_MILLIS);
        for (AbstractAircraft enemy : enemyAircrafts) {
            if (enemy instanceof AbstractEnemy) ((AbstractEnemy) enemy).updateEffects(STEP_MILLIS);
        }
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
        int bossHp = BOSS_BASE_HP + bossSpawnCount * 100;
        int bossX = GameBounds.WIDTH / 2;
        enemyAircrafts.add(new BossEnemy(bossX, 100, 3, 0, bossHp, 500));
        bossSpawned = true;
        bossSpawnCount++;
        emit(AudioCue.BOSS_APPEAR);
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
        for (BaseProp p : props) {
            p.forward();
            if (p.getLocationY() >= GameBounds.HEIGHT) p.vanish();
        }
    }

    private void aircraftsMoveAction() {
        for (AbstractAircraft e : enemyAircrafts) e.forward();
    }

    /** 碰撞、掉落与计分；死亡后不再处理本帧的拾取。 */
    private void crashCheckAction() {
        if (heroAircraft.notValid()) return;
        for (BaseBullet bullet : enemyBullets) {
            if (bullet.notValid()) continue;
            if (heroAircraft.crash(bullet)) {
                heroAircraft.decreaseHp(bullet.getPower());
                bullet.vanish();
                emit(AudioCue.HIT);
                if (heroAircraft.notValid()) return;
            }
        }
        for (BaseBullet bullet : heroBullets) {
            if (bullet.notValid()) continue;
            for (AbstractAircraft enemy : enemyAircrafts) {
                if (enemy.notValid()) continue;
                if (enemy.crash(bullet)) {
                    enemy.decreaseHp(bullet.getPower());
                    bullet.vanish();
                    emit(AudioCue.HIT);
                    if (enemy.notValid() && enemy instanceof AbstractEnemy) {
                        score += ((AbstractEnemy) enemy).getScore();
                        String propType = ((AbstractEnemy) enemy).dropProp();
                        if (propType != null) {
                            props.add(PropFactory.createProp(propType,
                                    enemy.getLocationX(), enemy.getLocationY()));
                        }
                        emit(AudioCue.EXPLOSION);
                        if (enemy instanceof BossEnemy) emit(AudioCue.BOSS_DEFEATED);
                    }
                    break;
                }
            }
        }
        for (AbstractAircraft enemy : enemyAircrafts) {
            if (!enemy.notValid() && enemy.crash(heroAircraft)) {
                enemy.vanish();
                heroAircraft.decreaseHp(Integer.MAX_VALUE);
                return;
            }
        }
        enemyAircrafts.removeIf(AbstractFlyingObject::notValid);
        for (BaseProp prop : props) {
            if (prop.notValid() || !heroAircraft.crash(prop)) continue;
            if (prop instanceof PropSubject) {
                PropSubject subject = (PropSubject) prop;
                for (AbstractAircraft enemy : enemyAircrafts) {
                    if (!enemy.notValid() && enemy instanceof EnemyObserver) {
                        subject.addObserver((EnemyObserver) enemy);
                    }
                }
            }
            if (prop instanceof FireProp) {
                heroAircraft.activatePowerUp(new ScatterShoot(30, true), 10000);
            } else if (prop instanceof SuperFireProp) {
                heroAircraft.activatePowerUp(new RingShoot(30, 20, true), 10000);
            }
            prop.effect(heroAircraft);
            if (prop instanceof BombProp) {
                Iterator<AbstractAircraft> enemies = enemyAircrafts.iterator();
                while (enemies.hasNext()) {
                    AbstractAircraft enemy = enemies.next();
                    if (enemy.notValid() && enemy instanceof AbstractEnemy) {
                        score += ((AbstractEnemy) enemy).getScore();
                        enemies.remove(); // 本次炸弹已结算，后续炸弹不再重复加分。
                    }
                }
                emit(AudioCue.EXPLOSION);
            } else {
                emit(AudioCue.SUPPLY);
            }
            prop.vanish();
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
        if ((heroAircraft.notValid() || heroAircraft.getHp() <= 0) && !gameOver) {
            gameOver = true;
            heroAircraft.cleanup();
            emit(AudioCue.GAME_OVER);
        }
    }

    private void updateDifficultyProgression() {
        if ("hard".equals(difficulty) && score >= 1000) {
            enemySpawnCycle = Math.max(8, enemySpawnCycle - 1);
        }
    }
}
