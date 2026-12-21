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
// 职责：游戏逻辑中心：每次 step 按生成、射击、移动、碰撞、清理、结束判断推进一帧。只管理规则与状态，不绘制页面、不操作网络。MySurfaceView 的游戏线程调用它。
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

    // 绑定可选音频事件端口；逻辑层只发事件，不直接调用 Android 播放器。
    public void setAudioSink(AudioSink sink) {
        this.audioSink = sink;
    }

    // 有接收端时转发音频事件，没有接入音频也不影响游戏。
    private void emit(AudioCue cue) {
        if (audioSink != null) audioSink.cue(cue);
    }

    private int enemyMaxNumber = 5;
    private int enemySpawnCycle = 20;
    private int enemySpawnCounter = 0;
    private int bossScoreThreshold = 500;
    private boolean bossSpawned = false;
    private int bossSpawnCount = 0;

    // 保存本局难度、设置生成参数并创建英雄机；开始运行要由绘制线程继续调用 step。
    public GameCore(String difficulty) {
        this.difficulty = difficulty;
        initDifficultyParams();
        this.heroAircraft = new HeroAircraft();
    }

    // 按难度设置敌机上限、生成周期和 Boss 出现分数；简单难度基本不触发 Boss。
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
    // 一次逻辑帧：更新限时效果，再生成、射击、移动、碰撞、清理并判断结束；游戏结束后不再推进。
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

    // 按帧计数控制生成间隔并限制数量，用随机值选择具体工厂创建敌机。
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

    // 达到分数且当前未生成 Boss 时创建，配置本轮血量并发出 Boss 出现音频事件。
    private void generateBoss() {
        if (bossSpawned || score < bossScoreThreshold) return;
        int bossHp = BOSS_BASE_HP + bossSpawnCount * 100;
        int bossX = GameBounds.WIDTH / 2;
        enemyAircrafts.add(new BossEnemy(bossX, 100, 3, 0, bossHp, 500));
        bossSpawned = true;
        bossSpawnCount++;
        emit(AudioCue.BOSS_APPEAR);
    }

    // 调用英雄机和敌机的射击策略，把返回子弹加入各自阵营集合；射击周期由飞机控制。
    private void shootAction() {
        List<BaseBullet> shots = heroAircraft.shoot();
        if (shots != null && !shots.isEmpty()) heroBullets.addAll(shots);
        for (AbstractAircraft enemy : enemyAircrafts) {
            List<BaseBullet> bullets = enemy.shoot();
            if (bullets != null && !bullets.isEmpty()) enemyBullets.addAll(bullets);
        }
    }

    // 推进双方子弹位置，子弹类自行标记出界。
    private void bulletsMoveAction() {
        for (BaseBullet b : heroBullets) b.forward();
        for (BaseBullet b : enemyBullets) b.forward();
    }

    // 推进道具并把离开下边界的道具标为失效。
    private void propsMoveAction() {
        for (BaseProp p : props) {
            p.forward();
            if (p.getLocationY() >= GameBounds.HEIGHT) p.vanish();
        }
    }

    // 推进敌机位置，英雄机由触摸移动而不在这里自动运动。
    private void aircraftsMoveAction() {
        for (AbstractAircraft e : enemyAircrafts) e.forward();
    }

    /** 碰撞、掉落与计分；死亡后不再处理本帧的拾取。 */
    // 依次处理敌弹打英雄、我方子弹打敌机、撞机及拾取；击杀计分、道具掉落和事件通知在同一游戏线程完成。
    private void crashCheckAction() {
        if (heroAircraft.notValid()) return;
        // 碰撞阶段 1：敌弹命中英雄；立即消耗子弹，英雄死亡后本帧不再继续拾取道具。
        for (BaseBullet bullet : enemyBullets) {
            if (bullet.notValid()) continue;
            if (heroAircraft.crash(bullet)) {
                heroAircraft.decreaseHp(bullet.getPower());
                bullet.vanish();
                emit(AudioCue.HIT);
                if (heroAircraft.notValid()) return;
            }
        }
        // 碰撞阶段 2：我方子弹命中敌机；击毁时加分、掉落、发音频事件，并停止同一子弹继续命中。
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
        // 碰撞阶段 3：英雄与有效敌机直接相撞，当前规则使英雄死亡。
        for (AbstractAircraft enemy : enemyAircrafts) {
            if (!enemy.notValid() && enemy.crash(heroAircraft)) {
                enemy.vanish();
                heroAircraft.decreaseHp(Integer.MAX_VALUE);
                return;
            }
        }
        enemyAircrafts.removeIf(AbstractFlyingObject::notValid);
        // 碰撞阶段 4：只对有效且与英雄相交的道具应用效果，拾取后标为失效。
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

    // 把触摸转换后的逻辑坐标夹在合法范围内，按飞机半宽高保证整架飞机不越出边界。
    public void moveHeroTo(float x, float y) {
        if (gameOver) return;
        int halfWidth = (heroAircraft.getWidth() + 1) / 2;
        int halfHeight = (heroAircraft.getHeight() + 1) / 2;
        heroAircraft.setLocation(
                Math.max(halfWidth, Math.min(x, GameBounds.WIDTH - halfWidth)),
                Math.max(halfHeight, Math.min(y, GameBounds.HEIGHT - halfHeight)));
    }

    // 统一移除已经失效的子弹、敌机和道具，防止继续绘制或重复碰撞。
    private void postProcessAction() {
        enemyBullets.removeIf(AbstractFlyingObject::notValid);
        heroBullets.removeIf(AbstractFlyingObject::notValid);
        enemyAircrafts.removeIf(AbstractFlyingObject::notValid);
        props.removeIf(AbstractFlyingObject::notValid);
    }

    // 英雄机死亡时只设置一次 gameOver，清理强化状态并发出结束音效事件。
    private void checkResultAction() {
        if ((heroAircraft.notValid() || heroAircraft.getHp() <= 0) && !gameOver) {
            gameOver = true;
            heroAircraft.cleanup();
            emit(AudioCue.GAME_OVER);
        }
    }

    // 困难难度达到指定分数后缩短敌机生成周期，并保留最小周期。
    private void updateDifficultyProgression() {
        if ("hard".equals(difficulty) && score >= 1000) {
            enemySpawnCycle = Math.max(8, enemySpawnCycle - 1);
        }
    }
}
