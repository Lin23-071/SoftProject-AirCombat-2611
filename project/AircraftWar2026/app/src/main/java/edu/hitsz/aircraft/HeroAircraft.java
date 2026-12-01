package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;

import edu.hitsz.strategy.*;




/**
 * 英雄飞机，游戏玩家操控
 * @author hitsz
 */

public class HeroAircraft extends AbstractAircraft {


    private int powerUpRemainingMillis;
    private final ShootStrategy normalStrategy = new StraightShoot(30);

    public HeroAircraft() {
        super(GameBounds.WIDTH / 2, GameBounds.HEIGHT, 0, 0, 1000);
        locationY -= Math.max(1, getHeight());

        this.shootStrategy = normalStrategy;
        this.shootCycle = 20;
    }

    /** 强化与游戏逻辑在同一线程更新；再次拾取覆盖策略并刷新时间。 */
    public void activatePowerUp(ShootStrategy strategy, int durationMillis) {
        shootStrategy = strategy;
        powerUpRemainingMillis = Math.max(0, durationMillis);
        if (powerUpRemainingMillis == 0) cleanup();
    }

    /** 只消耗正在游戏的时间；暂停时不调用。 */
    public void updatePowerUp(int elapsedMillis) {
        if (powerUpRemainingMillis <= 0) return;
        powerUpRemainingMillis = Math.max(0, powerUpRemainingMillis - elapsedMillis);
        if (powerUpRemainingMillis == 0) cleanup();
    }

    public void cleanup() {
        powerUpRemainingMillis = 0;
        shootStrategy = normalStrategy;
    }

    @Override
    public void forward() {
    }


    /**
     * 增加血量（不超过最大血量）
     * @param increase 增加的血量值
     */

    public void increaseHp(int increase) {
        if (!notValid()) hp = Math.min(maxHp, hp + increase);
    }
}
