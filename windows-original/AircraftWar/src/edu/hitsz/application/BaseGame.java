package edu.hitsz.application;

import javax.swing.JOptionPane;
import edu.hitsz.aircraft.*;
import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.basic.AbstractFlyingObject;
import edu.hitsz.dao.PlayerScore;
import edu.hitsz.dao.ScoreDao;
import edu.hitsz.dao.ScoreDaoImpl;
import edu.hitsz.factory.simple_prop.PropFactory;
import edu.hitsz.prop.*;
import edu.hitsz.observer.EnemyObserver;
import edu.hitsz.observer.PropSubject;
import edu.hitsz.strategy.RingShoot;
import edu.hitsz.strategy.ScatterShoot;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import java.util.Timer;

/**
 * 游戏抽象基类（模板模式）
 * 定义游戏主流程骨架，具体难度差异由子类实现
 */
public abstract class BaseGame extends JPanel {

    //通用成员变量

    protected int backGroundTop = 0;
    protected final Timer timer;
    protected final int timeInterval = 40;

    protected final HeroAircraft heroAircraft;
    protected final List<AbstractAircraft> enemyAircrafts;
    protected final List<BaseBullet> heroBullets;
    protected final List<BaseBullet> enemyBullets;
    protected final List<BaseProp> props;

    protected int enemyMaxNumber = 5;
    protected double enemySpawnCycle = 20;
    protected int enemySpawnCounter = 0;

    protected double shootCycle = 20;
    protected int shootCounter = 0;

    protected int score = 0;
    protected boolean gameOverFlag = false;

    protected ScoreDao scoreDao;
    protected String difficulty;

    // Boss 相关
    protected boolean bossSpawned = false;
    protected int bossScoreThreshold = 500;

    // 构造函数

    public BaseGame(String difficulty) {
        this.difficulty = difficulty;

        initDifficultyParams();

        heroAircraft = HeroAircraft.getInstance();

        enemyAircrafts = new LinkedList<>();
        heroBullets = new LinkedList<>();
        enemyBullets = new LinkedList<>();
        props = new LinkedList<>();

        new HeroController(this, heroAircraft);
        this.timer = new Timer("game-action-timer", true);
        scoreDao = new ScoreDaoImpl();
    }

    // 抽象方法

    /** 初始化难度参数 */
    protected abstract void initDifficultyParams();

    /** 生成敌机*/
    protected abstract void generateEnemy();

    /** 生成 Boss（简单no，困难special） */
    protected abstract void generateBoss();

    // 钩子方法

    /** 难度递进逻辑（普通/困难need，简单模式no） */
    protected void updateDifficultyProgression() {
        // 默认空实现
    }

    // 固定方法

    private void shootAction() {
        // 英雄机射击：每帧调用，由英雄机内部周期控制
        List<BaseBullet> heroBulletsShot = heroAircraft.shoot();
        if (heroBulletsShot != null && !heroBulletsShot.isEmpty()) {
            heroBullets.addAll(heroBulletsShot);
        }

        // 敌机每帧尝试射击，具体节奏由各敌机内部 shootCycle 控制
        for (AbstractAircraft enemy : enemyAircrafts) {
            List<BaseBullet> bullets = enemy.shoot();
            if (bullets != null && !bullets.isEmpty()) {
                enemyBullets.addAll(bullets);
            }
        }
    }

    private void bulletsMoveAction() {
        for (BaseBullet bullet : heroBullets) {
            bullet.forward();
        }
        for (BaseBullet bullet : enemyBullets) {
            bullet.forward();
        }
    }

    private void propsMoveAction() {
        for (BaseProp prop : props) {
            prop.forward();
        }
    }

    private void aircraftsMoveAction() {
        for (AbstractAircraft enemyAircraft : enemyAircrafts) {
            enemyAircraft.forward();
        }
    }

    private void crashCheckAction() {

        for (BaseBullet bullet : enemyBullets) {
            if (bullet.notValid()) {
                continue;
            }
            if (heroAircraft.crash(bullet)) {

                heroAircraft.decreaseHp(bullet.getPower());
                bullet.vanish();
                System.out.println("英雄机被击中！剩余生命值: " + heroAircraft.getHp());
            }
        }

        // 英雄子弹攻击敌机
        for (BaseBullet bullet : heroBullets) {
            if (bullet.notValid()) {
                continue;
            }
            for (AbstractAircraft enemyAircraft : enemyAircrafts) {
                if (enemyAircraft.notValid()) {
                    // 已被其他子弹击毁的敌机，不再检测
                    // 避免多个子弹重复击毁同一敌机的判定
                    continue;
                }
                if (enemyAircraft.crash(bullet)) {

                    AudioManager.getInstance().playBulletHit();

                    enemyAircraft.decreaseHp(bullet.getPower());
                    bullet.vanish();

                    if (enemyAircraft.notValid()) {
                        // 敌机死亡：获得分数 + 道具掉落
                        if (enemyAircraft instanceof AbstractEnemy) {
                            AbstractEnemy enemy = (AbstractEnemy) enemyAircraft;
                            score += enemy.getScore();

                            // Boss 利用循环处理三个道具，防止道具重叠
                            if (enemy instanceof BossEnemy) {

                                AudioManager.getInstance().stopBossBgm();
                                AudioManager.getInstance().playBgm();

                                String[] types = {"blood", "fire", "superfire", "bomb", "freeze"};
                                for (int i = 0; i < 3; i++) {
                                    String propType = types[(int) (Math.random() * types.length)];
                                    // 分防止道具重叠
                                    int offsetX = (i - 1) * 30;
                                    int offsetY = -20;
                                    BaseProp prop = PropFactory.createProp(propType,
                                            enemy.getLocationX() + offsetX,
                                            enemy.getLocationY() + offsetY);
                                    props.add(prop);
                                    System.out.println("Boss 掉落道具！类型: " + propType + " 位置: x=" + (enemy.getLocationX() + offsetX));
                                }
                            } else {

                                String propType = enemy.dropProp();
                                if (propType != null) {
                                    BaseProp prop = PropFactory.createProp(propType, enemy.getLocationX(), enemy.getLocationY());
                                    props.add(prop);
                                    System.out.println("道具掉落！类型: " + propType);

                                    if (prop instanceof BombProp) {
                                        for (AbstractAircraft e : enemyAircrafts) {
                                            ((BombProp) prop).addObserver((EnemyObserver) e);
                                        }
                                    } else if (prop instanceof FreezeProp) {
                                        for (AbstractAircraft e : enemyAircrafts) {
                                            ((FreezeProp) prop).addObserver((EnemyObserver) e);
                                        }
                                    }
                                }
                            }

                        } else {
                            score += 10;
                        }
                    }
                }

                if (enemyAircraft.crash(heroAircraft) || heroAircraft.crash(enemyAircraft)) {
                    enemyAircraft.vanish();
                    heroAircraft.decreaseHp(Integer.MAX_VALUE);
                }
            }
        }

        Iterator<BaseProp> propIterator = props.iterator();
        while (propIterator.hasNext()) {
            BaseProp prop = propIterator.next();
            if (heroAircraft.crash(prop)) {

                AudioManager.getInstance().playPropGet();

                // 炸弹道具
                if (prop instanceof BombProp) {

                    ((BombProp) prop).activateEffect();

                    int bombScore = 0;
                    for (AbstractAircraft enemy : enemyAircrafts) {
                        if (enemy.notValid() && enemy instanceof AbstractEnemy) {
                            bombScore += ((AbstractEnemy) enemy).getScore();
                        }
                    }
                    score += bombScore;
                    System.out.println("炸弹摧毁敌机，获得 " + bombScore + " 分！");
                }

                else if (prop instanceof FreezeProp) {
                    ((FreezeProp) prop).activateEffect();
                }

                else if (prop instanceof FireProp) {
                    heroAircraft.switchStrategyWithTimer(new ScatterShoot(30, true), 10);
                }

                else if (prop instanceof SuperFireProp) {
                    heroAircraft.switchStrategyWithTimer(new RingShoot(30,20,true), 10);
                }

                prop.effect(heroAircraft);
                prop.vanish();
                propIterator.remove();
                System.out.println("拾取道具: " + prop.getClass().getSimpleName());
            }
        }

    }

    private void postProcessAction() {
        int beforeEnemy = enemyAircrafts.size();

        for (AbstractAircraft enemy : enemyAircrafts) {
            if (enemy.notValid() && enemy instanceof EnemyObserver) {
                for (BaseProp prop : props) {
                    if (prop instanceof PropSubject) {
                        ((PropSubject) prop).removeObserver((EnemyObserver) enemy);
                    }
                }
            }
        }

        enemyBullets.removeIf(AbstractFlyingObject::notValid);
        heroBullets.removeIf(AbstractFlyingObject::notValid);
        enemyAircrafts.removeIf(AbstractFlyingObject::notValid);
        props.removeIf(AbstractFlyingObject::notValid);

        int afterEnemy = enemyAircrafts.size();
        if (beforeEnemy != afterEnemy) {
            System.out.println("【调试】移除了 " + (beforeEnemy - afterEnemy) + " 个无效敌机");
        }
    }

    private void checkResultAction(){
        if (heroAircraft.getHp() <= 0) {

            AudioManager.getInstance().playGameOver();
            AudioManager.getInstance().stopAll();

            saveScoreAndShowRanking();

            timer.cancel();
            gameOverFlag = true;
            System.out.println("Game Over!");
        }
    }

    private void saveScoreAndShowRanking() {

        String playerName = JOptionPane.showInputDialog(
                null,
                "游戏结束！得分：" + this.score + "\n请输入你的名字：",
                "保存得分",
                JOptionPane.PLAIN_MESSAGE
        );

        if (playerName == null || playerName.trim().isEmpty()) {
            playerName = "Player";
        }

        String date = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                .format(new java.util.Date());

        PlayerScore playerScore = new PlayerScore(playerName, this.score, date);

        scoreDao.addScore(playerScore, this.difficulty);

        List<PlayerScore> scores = scoreDao.getAllScores(this.difficulty);

        System.out.println("\n========== 排行榜 (" + getDifficultyName(this.difficulty) + "模式) ==========");
        System.out.println("名次\t玩家名\t\t得分\t\t时间");
        for (int i = 0; i < scores.size(); i++) {
            PlayerScore s = scores.get(i);
            System.out.printf("%d\t%-10s\t%d\t\t%s\n",
                    i + 1, s.getPlayerName(), s.getScore(), s.getDate());
        }
        System.out.println("==================================================");
    }

    // 模板方法

    public final void action() {
        TimerTask task = new TimerTask() {
            @Override
            public void run() {
                generateEnemy();
                generateBoss();
                shootAction();
                bulletsMoveAction();
                propsMoveAction();
                aircraftsMoveAction();
                crashCheckAction();
                postProcessAction();
                repaint();
                checkResultAction();
                updateDifficultyProgression();
            }
        };
        timer.schedule(task, 0, timeInterval);
    }

    // 绘制方法

    @Override
    public void paint(Graphics g) {
        super.paint(g);

        g.drawImage(ImageManager.BACKGROUND_IMAGE, 0, this.backGroundTop - Main.WINDOW_HEIGHT, null);
        g.drawImage(ImageManager.BACKGROUND_IMAGE, 0, this.backGroundTop, null);
        this.backGroundTop += 1;
        if (this.backGroundTop == Main.WINDOW_HEIGHT) {
            this.backGroundTop = 0;
        }

        paintImageWithPositionRevised(g, enemyBullets);
        paintImageWithPositionRevised(g, heroBullets);
        paintImageWithPositionRevised(g, props);
        paintImageWithPositionRevised(g, enemyAircrafts);

        g.drawImage(ImageManager.HERO_IMAGE,
                heroAircraft.getLocationX() - ImageManager.HERO_IMAGE.getWidth() / 2,
                heroAircraft.getLocationY() - ImageManager.HERO_IMAGE.getHeight() / 2, null);

        paintScoreAndLife(g);
    }

    protected void paintImageWithPositionRevised(Graphics g, List<? extends AbstractFlyingObject> objects) {
        if (objects.isEmpty()) return;
        for (AbstractFlyingObject object : objects) {
            if (object.notValid()) continue;
            BufferedImage image = object.getImage();
            g.drawImage(image, object.getLocationX() - image.getWidth() / 2,
                    object.getLocationY() - image.getHeight() / 2, null);
        }
    }

    protected void paintScoreAndLife(Graphics g) {
        g.setColor(Color.RED);
        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        g.drawString("SCORE: " + this.score, 10, 25);
        g.drawString("LIFE: " + this.heroAircraft.getHp(), 10, 45);
    }

    // 辅助方法

    protected String getDifficultyName(String difficulty) {
        switch (difficulty) {
            case "easy": return "简单";
            case "hard": return "困难";
            default: return "普通";
        }
    }
}