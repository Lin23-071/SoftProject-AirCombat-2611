package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;

import edu.hitsz.strategy.*;



import java.util.Timer;
import java.util.TimerTask;

/**
 * 英雄飞机，游戏玩家操控
 * @author hitsz
 */

public class HeroAircraft extends AbstractAircraft {

    //new_0327:这里应该是新增了一个防止重复创建（单例模式）
    private static HeroAircraft instance = null;

    private Timer powerUpTimer;
    private ShootStrategy normalStrategy;

    //change_0327:单例模式修改public->private
    private HeroAircraft(int locationX, int locationY, int speedX, int speedY, int hp) {
        super(locationX, locationY, speedX, speedY, hp);

        this.normalStrategy = new StraightShoot(30);
        this.shootStrategy = normalStrategy;
        this.shootCycle = 20;
    }

    //策略切换，用于吃到道具之后的弹道切换
    public void switchStrategy(ShootStrategy strategy) {
        this.shootStrategy = strategy;
        System.out.println("英雄机切换射击策略: " + strategy.getClass().getSimpleName());
    }

    // 🆕 带计时器的策略切换方法
    public void switchStrategyWithTimer(ShootStrategy strategy, int durationSeconds) {
        // 取消之前的计时器
        cancelTimer();

        // 切换策略
        this.shootStrategy = strategy;
        System.out.println("英雄机切换射击策略: " + strategy.getClass().getSimpleName() + "，持续 " + durationSeconds + " 秒");

        // 启动计时器
        powerUpTimer = new Timer(true);
        powerUpTimer.schedule(new TimerTask() {
            @Override
            public void run() {
                shootStrategy = normalStrategy;
                System.out.println("道具效果结束，英雄机恢复直射状态");
                cancelTimer();
            }
        }, durationSeconds * 1000L);
    }

    // 🆕 取消计时器
    private void cancelTimer() {
        if (powerUpTimer != null) {
            powerUpTimer.cancel();
            powerUpTimer = null;
        }
    }

    // 🆕 游戏结束时清理计时器
    public void cleanup() {
        cancelTimer();
    }

    @Override
    public void forward() {
    }

    public static HeroAircraft getInstance() {
        if (instance == null) {
            int[] size = edu.hitsz.basic.SpriteSize.get("HeroAircraft");
            int heroHeight = size == null ? 0 : size[1];
            instance = new HeroAircraft(
                    GameBounds.WIDTH / 2,
                    GameBounds.HEIGHT - heroHeight,
                    0, 0, 1000
            );
        }
        return instance;
    }

    /**
     * 增加血量（不超过最大血量）
     * @param increase 增加的血量值
     */

    public void increaseHp(int increase) {
        this.hp += increase;
        if (this.hp > this.maxHp) {
            this.hp = this.maxHp;
        }
    }
}
