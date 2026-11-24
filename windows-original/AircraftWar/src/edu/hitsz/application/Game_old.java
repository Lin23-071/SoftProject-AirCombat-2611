//package edu.hitsz.application;
//
//import edu.hitsz.observer.EnemyObserver;
//import edu.hitsz.observer.PropSubject;
//import javax.swing.JOptionPane;
//
//import edu.hitsz.dao.PlayerScore;
//import edu.hitsz.dao.ScoreDao;
//import edu.hitsz.dao.ScoreDaoImpl;
//import edu.hitsz.factory.method_enemy.*;
//import edu.hitsz.factory.simple_prop.PropFactory;
//
//import edu.hitsz.aircraft.*;
//import edu.hitsz.prop.*;
//import edu.hitsz.bullet.BaseBullet;
//import edu.hitsz.basic.AbstractFlyingObject;
//import edu.hitsz.prop.BaseProp;
//import edu.hitsz.strategy.RingShoot;
//import edu.hitsz.strategy.ScatterShoot;
//
//import javax.swing.*;
//import java.awt.*;
//import java.awt.image.BufferedImage;
//import java.util.*;
//import java.util.List;
//import java.util.Timer;
//
///**
// * 游戏主面板，游戏启动
// * @author hitsz
// */
//public class Game_old extends JPanel {
//
//    private int backGroundTop = 0;
//
//    //调度器, 用于定时任务调度
//    private final Timer timer;
//    //时间间隔(ms)，控制刷新频率
//    private final int timeInterval = 40;
//
//    private final HeroAircraft heroAircraft;
//    private final List<AbstractAircraft> enemyAircrafts;
//    private final List<BaseBullet> heroBullets;
//    private final List<BaseBullet> enemyBullets;
//    private final List<BaseProp> props;  // 道具列表
//
//    //屏幕中出现的敌机最大数量
//    private int enemyMaxNumber = 5;
//
//    //敌机生成周期
//    protected double enemySpawnCycle  =  20;
//    private int enemySpawnCounter = 0;
//
//    //英雄机和敌机射击周期
//    protected double shootCycle = 20;
//    private int shootCounter = 0;
//
//    //当前玩家分数
//    private int score = 0;
//
//    //游戏结束标志
//    private boolean gameOverFlag = false;
//    //笔记：单例想要的封装效果：使用和创建分离，这样的话就可以
//
//    // 🆕 DAO 模式：得分排行榜
//    private ScoreDao scoreDao;
//
//    private String difficulty;
//
//    public Game_old(String difficulty) {
//        this.difficulty = difficulty;
//
//        // 根据难度调整参数
//        switch (difficulty) {
//            case "easy":
//                enemyMaxNumber = 3;
//                enemySpawnCycle = 30;
//                break;
//            case "hard":
//                enemyMaxNumber = 8;
//                enemySpawnCycle = 15;
//                break;
//            default: // normal
//                enemyMaxNumber = 5;
//                enemySpawnCycle = 20;
//                break;
//        }
//
//        heroAircraft = HeroAircraft.getInstance();
//
//        //new_0327:新增了一个单例实现效果测试
//        HeroAircraft test1 = HeroAircraft.getInstance();
//        HeroAircraft test2 = HeroAircraft.getInstance();
//        System.out.println("是否同一个对象: " + (test1 == test2));
//
//        enemyAircrafts = new LinkedList<>();
//        heroBullets = new LinkedList<>();
//        enemyBullets = new LinkedList<>();
//        props = new LinkedList<>();//新增初始化
//
//        //启动英雄机鼠标监听
//        new HeroController(this, heroAircraft);
//
//        this.timer = new Timer("game-action-timer", true);
//
//
//        // 🆕 初始化 DAO
//        scoreDao = new ScoreDaoImpl();
//
//    }
//
//    /**
//     * 游戏启动入口，执行游戏逻辑
//     */
//    public void action() {
//
//        // 游戏开始时播放背景音乐
//        AudioManager.getInstance().playBgm();
//
//        // 定时任务：绘制、对象产生、碰撞判定、及结束判定
//        TimerTask task = new TimerTask() {
//            @Override
//            public void run() {
//
//                enemySpawnCounter++;
//
//                System.out.println("【调试】enemySpawnCounter: " + enemySpawnCounter + " / " + enemySpawnCycle);
//
//                if (enemySpawnCounter >= enemySpawnCycle) {
//                    enemySpawnCounter = 0;
//
//                    System.out.println("【调试】当前敌机数量: " + enemyAircrafts.size() + " / " + enemyMaxNumber);
//
//                    if (enemyAircrafts.size() < enemyMaxNumber) {
//
//                        System.out.println("【调试】开始生成敌机");
//
//                        // 随机决定生成普通敌机还是精英敌机
//                        double random = Math.random();
//
//                        int x = (int) (Math.random() * (Main.WINDOW_WIDTH - ImageManager.MOB_ENEMY_IMAGE.getWidth()));
//                        int y = (int) (Math.random() * Main.WINDOW_HEIGHT * 0.05);
//
//                        AbstractEnemy enemy;
//                        EnemyFactory factory;
//
//                        if (random < 0.4) {
//                            factory = new MobEnemyFactory();
//                        } else if (random < 0.6) {
//                            factory = new EliteEnemyFactory();
//                        } else if (random < 0.8) {
//                            factory = new ElitePlusEnemyFactory();
//                        } else {
//                            factory = new EliteProEnemyFactory();
//                        }
//
//                        enemy = factory.createEnemy(x, y);
//                        enemyAircrafts.add(enemy);
//
//                        // 将新生成的敌机注册到所有道具的观察者列表中
//                        for (BaseProp prop : props) {
//                            if (prop instanceof  PropSubject){
//                                ((PropSubject) prop).addObserver((EnemyObserver) enemy);
//                            }
//                        }
//                    }
//                }
//
//                // ========== 新增：检查 Boss 生成 ==========
//                checkBossSpawn();
//
//                // 飞机发射子弹
//                shootAction();
//                // 子弹移动
//                bulletsMoveAction();
//                // 道具移动（new
//                propsMoveAction();
//                // 飞机移动
//                aircraftsMoveAction();
//                // 撞击检测
//                crashCheckAction();
//                // 后处理
//                postProcessAction();
//                // 重绘界面
//                repaint();
//                // 游戏结束检查
//                checkResultAction();
//            }
//        };
//        // 以固定延迟时间进行执行：本次任务执行完成后，延迟 timeInterval 再执行下一次
//        timer.schedule(task,0,timeInterval);
//
//    }
//
//    private boolean bossSpawned = false;
//    private int bossScoreThreshold = 500;
//
//    /**
//     * 检查并生成 Boss 敌机
//     */
//    private void checkBossSpawn() {
//
//        System.out.println("【调试】checkBossSpawn: score=" + score + ", bossSpawned=" + bossSpawned + ", threshold=" + bossScoreThreshold);
//
//        // 未生成 Boss 且分数达到阈值
//        if (!bossSpawned && score >= bossScoreThreshold) {
//
//            // 🆕 停止普通背景音乐，播放 Boss 音乐
//            AudioManager.getInstance().stopBgm();
//            AudioManager.getInstance().playBossBgm();
//
//            System.out.println("【调试】 生成 Boss ");
//
//            int bossX = Main.WINDOW_WIDTH / 2;
//            int bossY = 100;
//            int bossSpeedX = 3;
//            int bossSpeedY = 0;
//            int bossHp = 200;
//            int bossScore = 500;
//
//            BossEnemy boss = new BossEnemy(bossX, bossY, bossSpeedX, bossSpeedY, bossHp, bossScore);
//            enemyAircrafts.add(boss);
//            bossSpawned = true;
//
//            System.out.println("Boss 出现！");
//        }
//    }
//
//    //***********************
//    //      Action 各部分
//    //***********************
//
//    private void shootAction() {
//        // 英雄机射击：每帧调用，由英雄机内部周期控制
//        List<BaseBullet> heroBulletsShot = heroAircraft.shoot();
//        if (heroBulletsShot != null && !heroBulletsShot.isEmpty()) {
//            heroBullets.addAll(heroBulletsShot);
//        }
//
//        // 敌机每帧尝试射击，具体节奏由各敌机内部 shootCycle 控制
//        for (AbstractAircraft enemy : enemyAircrafts) {
//            List<BaseBullet> bullets = enemy.shoot();
//            if (bullets != null && !bullets.isEmpty()) {
//                enemyBullets.addAll(bullets);
//            }
//        }
//    }
//
//    private void bulletsMoveAction() {
//        for (BaseBullet bullet : heroBullets) {
//            bullet.forward();
//        }
//        for (BaseBullet bullet : enemyBullets) {
//            bullet.forward();
//        }
//    }
//
//    private void aircraftsMoveAction() {
//        for (AbstractAircraft enemyAircraft : enemyAircrafts) {
//            enemyAircraft.forward();
//        }
//    }
//
//    /**
//     * 道具移动
//     */
//    private void propsMoveAction() {
//        for (BaseProp prop : props) {
//            prop.forward();
//        }
//    }
//
//
//    /**
//     * 碰撞检测：
//     * 1. 敌机攻击英雄
//     * 2. 英雄攻击/撞击敌机
//     * 3. 英雄获得补给
//     */
//    private void crashCheckAction() {
//        // TODO 敌机子弹攻击英雄机
//
//        // 英雄子弹攻击敌机
//        for (BaseBullet bullet : heroBullets) {
//            if (bullet.notValid()) {
//                continue;
//            }
//            for (AbstractAircraft enemyAircraft : enemyAircrafts) {
//                if (enemyAircraft.notValid()) {
//                    // 已被其他子弹击毁的敌机，不再检测
//                    // 避免多个子弹重复击毁同一敌机的判定
//                    continue;
//                }
//                if (enemyAircraft.crash(bullet)) {
//                    // 击中敌机音效
//                    AudioManager.getInstance().playBulletHit();
//
//                    enemyAircraft.decreaseHp(bullet.getPower());
//                    bullet.vanish();
//
//                    if (enemyAircraft.notValid()) {
//                        // 敌机死亡：获得分数 + 道具掉落
//                        if (enemyAircraft instanceof AbstractEnemy) {
//                            AbstractEnemy enemy = (AbstractEnemy) enemyAircraft;
//                            score += enemy.getScore();   // 加分
//
//                            // Boss 利用循环处理三个道具，防止道具重叠
//                            if (enemy instanceof BossEnemy) {
//
//                                // 🆕 Boss 死亡，停止 Boss 音乐，恢复普通背景音乐
//                                AudioManager.getInstance().stopBossBgm();
//                                AudioManager.getInstance().playBgm();
//
//                                String[] types = {"blood", "fire", "superfire", "bomb", "freeze"};
//                                for (int i = 0; i < 3; i++) {
//                                    String propType = types[(int) (Math.random() * types.length)];
//                                    // 分防止道具重叠
//                                    int offsetX = (i - 1) * 30;
//                                    int offsetY = -20;
//                                    BaseProp prop = PropFactory.createProp(propType,
//                                            enemy.getLocationX() + offsetX,
//                                            enemy.getLocationY() + offsetY);
//                                    props.add(prop);
//                                    System.out.println("Boss 掉落道具！类型: " + propType + " 位置: x=" + (enemy.getLocationX() + offsetX));
//                                }
//                            } else {
//                                // 普通敌机掉落逻辑
//                                String propType = enemy.dropProp();
//                                if (propType != null) {
//                                    BaseProp prop = PropFactory.createProp(propType, enemy.getLocationX(), enemy.getLocationY());
//                                    props.add(prop);
//                                    System.out.println("道具掉落！类型: " + propType);
//
//                                    if (prop instanceof BombProp) {
//                                        for (AbstractAircraft e : enemyAircrafts) {
//                                            ((BombProp) prop).addObserver((EnemyObserver) e);
//                                        }
//                                    } else if (prop instanceof FreezeProp) {
//                                        for (AbstractAircraft e : enemyAircrafts) {
//                                            ((FreezeProp) prop).addObserver((EnemyObserver) e);
//                                        }
//                                    }
//                                }
//                            }
//
//                        } else {
//                            score += 10;
//                        }
//                    }
//                }
//                // 英雄机 与 敌机 相撞，均损毁
//                if (enemyAircraft.crash(heroAircraft) || heroAircraft.crash(enemyAircraft)) {
//                    enemyAircraft.vanish();
//                    heroAircraft.decreaseHp(Integer.MAX_VALUE);
//                }
//            }
//        }
//
//        Iterator<BaseProp> propIterator = props.iterator();
//        while (propIterator.hasNext()) {
//            BaseProp prop = propIterator.next();
//            if (heroAircraft.crash(prop)) {
//                // 拾取道具音效
//                AudioManager.getInstance().playPropGet();
//
//                // 炸弹道具
//                if (prop instanceof BombProp) {
//                    // 触发炸弹效果
//                    ((BombProp) prop).activateEffect();
//
//                    // 计算所有被炸弹摧毁敌机的分数
//                    int bombScore = 0;
//                    for (AbstractAircraft enemy : enemyAircrafts) {
//                        if (enemy.notValid() && enemy instanceof AbstractEnemy) {
//                            bombScore += ((AbstractEnemy) enemy).getScore();
//                        }
//                    }
//                    score += bombScore;
//                    System.out.println("炸弹摧毁敌机，获得 " + bombScore + " 分！");
//                }
//
//                // 冰冻道具
//                else if (prop instanceof FreezeProp) {
//                    ((FreezeProp) prop).activateEffect();
//                }
//
//                // 火力道具
//                else if (prop instanceof FireProp) {
//                    heroAircraft.switchStrategyWithTimer(new ScatterShoot(30, true), 10);
//                }
//
//                // 超级火力道具
//                else if (prop instanceof SuperFireProp) {
//                    heroAircraft.switchStrategyWithTimer(new RingShoot(30,20,true), 10);
//                }
//
//                // 加血道具（保持原有逻辑）
//                // 其他道具交给 effect() 方法处理
//
//                prop.effect(heroAircraft);
//                prop.vanish();
//                propIterator.remove();
//                System.out.println("拾取道具: " + prop.getClass().getSimpleName());
//            }
//        }
//
//    }
//
//
//    private void postProcessAction() {
//        int beforeEnemy = enemyAircrafts.size();
//
//        for (AbstractAircraft enemy : enemyAircrafts) {
//            if (enemy.notValid() && enemy instanceof EnemyObserver) {
//                for (BaseProp prop : props) {
//                    if (prop instanceof PropSubject) {
//                        ((PropSubject) prop).removeObserver((EnemyObserver) enemy);
//                    }
//                }
//            }
//        }
//
//        enemyBullets.removeIf(AbstractFlyingObject::notValid);
//        heroBullets.removeIf(AbstractFlyingObject::notValid);
//        enemyAircrafts.removeIf(AbstractFlyingObject::notValid);
//        props.removeIf(AbstractFlyingObject::notValid);
//
//        int afterEnemy = enemyAircrafts.size();
//        if (beforeEnemy != afterEnemy) {
//            System.out.println("【调试】移除了 " + (beforeEnemy - afterEnemy) + " 个无效敌机");
//        }
//    }
//
//    /**
//     * 检查游戏是否结束，若结束：关闭线程池
//     */
//    private void checkResultAction(){
//        // 游戏结束检查英雄机是否存活
//        if (heroAircraft.getHp() <= 0) {
//
//            // 🆕 游戏结束音效，停止所有音乐
//            AudioManager.getInstance().playGameOver();
//            AudioManager.getInstance().stopAll();
//
//            // 🆕 游戏结束时保存得分并显示排行榜
//            saveScoreAndShowRanking();
//
//            timer.cancel(); // 取消定时器并终止所有调度任务
//            gameOverFlag = true;
//            System.out.println("Game Over!");
//        }
//    }
//
//    /**
//     * 保存当前得分到文件并显示排行榜
//     */
//    private void saveScoreAndShowRanking() {
//        // 弹出输入框让玩家输入姓名
//        String playerName = JOptionPane.showInputDialog(
//                null,
//                "游戏结束！得分：" + this.score + "\n请输入你的名字：",
//                "保存得分",
//                JOptionPane.PLAIN_MESSAGE
//        );
//
//        // 如果玩家取消或没输入，使用默认名字
//        if (playerName == null || playerName.trim().isEmpty()) {
//            playerName = "Player";
//        }
//
//        // 获取当前时间
//        String date = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
//                .format(new java.util.Date());
//
//        // 创建得分记录（使用玩家输入的名字）
//        PlayerScore playerScore = new PlayerScore(playerName, this.score, date);
//
//        // 保存到文件（使用游戏难度）
//        scoreDao.addScore(playerScore, this.difficulty);
//
//        // 获取排行榜
//        List<PlayerScore> scores = scoreDao.getAllScores(this.difficulty);
//
//        // 打印排行榜
//        System.out.println("\n========== 排行榜 (" + getDifficultyName(this.difficulty) + "模式) ==========");
//        System.out.println("名次\t玩家名\t\t得分\t\t时间");
//        for (int i = 0; i < scores.size(); i++) {
//            PlayerScore s = scores.get(i);
//            System.out.printf("%d\t%-10s\t%d\t\t%s\n",
//                    i + 1, s.getPlayerName(), s.getScore(), s.getDate());
//        }
//        System.out.println("==================================================");
//    }
//
//
//    /**
//     * 获取难度中文名称
//     */
//    private String getDifficultyName(String difficulty) {
//        switch (difficulty) {
//            case "easy": return "简单";
//            case "hard": return "困难";
//            default: return "普通";
//        }
//    }
//
//
//    //***********************
//    //      Paint 各部分
//    //***********************
//    /**
//     * 重写 paint方法
//     * 通过重复调用paint方法，实现游戏动画
//     */
//    @Override
//    public void paint(Graphics g) {
//        super.paint(g);
//
//        // 绘制背景,图片滚动
//        g.drawImage(ImageManager.BACKGROUND_IMAGE, 0, this.backGroundTop - Main.WINDOW_HEIGHT, null);
//        g.drawImage(ImageManager.BACKGROUND_IMAGE, 0, this.backGroundTop, null);
//        this.backGroundTop += 1;
//        if (this.backGroundTop == Main.WINDOW_HEIGHT) {
//            this.backGroundTop = 0;
//        }
//
//        // 先绘制子弹，后绘制飞机
//        // 这样子弹显示在飞机的下层
//        paintImageWithPositionRevised(g, enemyBullets);
//        paintImageWithPositionRevised(g, heroBullets);
//
//        paintImageWithPositionRevised(g, props);
//
//        paintImageWithPositionRevised(g, enemyAircrafts);
//
//        g.drawImage(ImageManager.HERO_IMAGE, heroAircraft.getLocationX() - ImageManager.HERO_IMAGE.getWidth() / 2,
//                heroAircraft.getLocationY() - ImageManager.HERO_IMAGE.getHeight() / 2, null);
//
//        paintScoreAndLife(g);
//
//    }
//
//    private void paintImageWithPositionRevised(Graphics g, List<? extends AbstractFlyingObject> objects) {
//        if (objects.isEmpty()) {
//            return;
//        }
//
//        for (AbstractFlyingObject object : objects) {
//
//            if (object.notValid()) {
//                continue;
//            }
//
//            BufferedImage image = object.getImage();
//            assert image != null : objects.getClass().getName() + " has no image! ";
//            g.drawImage(image, object.getLocationX() - image.getWidth() / 2,
//                    object.getLocationY() - image.getHeight() / 2, null);
//        }
//    }
//
//    private void paintScoreAndLife(Graphics g) {
//        int x = 10;
//        int y = 25;
//        g.setColor(Color.RED);
//        g.setFont(new Font("SansSerif", Font.BOLD, 22));
//        g.drawString("SCORE: " + this.score, x, y);
//        y = y + 20;
//        g.drawString("LIFE: " + this.heroAircraft.getHp(), x, y);
//    }
//    /**
//     * 敌机死亡时生成道具
//     * @param enemy 死亡的敌机
//     */
//    private void generateProp(AbstractEnemy enemy) {
//        double dropRate;
//        if (enemy instanceof EliteEnemy) {
//            dropRate = 0.3;
//        } else if (enemy instanceof ElitePlusEnemy) {
//            dropRate = 0.3;
//        } else if (enemy instanceof EliteProEnemy) {
//            dropRate = 0.4;
//        } else if (enemy instanceof BossEnemy) {
//            dropRate = 1.0;
//        } else {
//            return;
//        }
//
//        if (Math.random() < dropRate) {
//            int x = enemy.getLocationX();
//            int y = enemy.getLocationY();
//
//            // 简单工厂部分
//            String[] propTypes = {"blood", "fire", "superfire"};
//            String type = propTypes[(int) (Math.random() * propTypes.length)];
//
//            BaseProp prop = PropFactory.createProp(type, x, y);
//
//            if (prop != null) {
//                props.add(prop);
//                System.out.println("道具掉落！类型: " + type);
//            }
//        }
//    }
//}
