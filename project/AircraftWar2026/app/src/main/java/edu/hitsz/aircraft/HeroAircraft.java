package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;

import edu.hitsz.strategy.*;




/**
 * 英雄飞机，游戏玩家操控
 * @author hitsz
 */

// 职责：玩家操控的英雄机：保存普通弹道与限时强化状态。触摸移动由 GameCore.moveHeroTo 驱动，不靠 forward 自动前进。
public class HeroAircraft extends AbstractAircraft {


    private int powerUpRemainingMillis;
    private final ShootStrategy normalStrategy = new StraightShoot(30);

    // 把英雄机放在场地下方，配置普通弹道、血量和射击周期。
    public HeroAircraft() {
        super(GameBounds.WIDTH / 2, GameBounds.HEIGHT, 0, 0, 1000);
        locationY -= Math.max(1, getHeight());

        this.shootStrategy = normalStrategy;
        this.shootCycle = 20;
    }

    /** 强化与游戏逻辑在同一线程更新；再次拾取覆盖策略并刷新时间。 */
    // 替换射击策略并重置强化倒计时，重复拾取刷新时长。
    public void activatePowerUp(ShootStrategy strategy, int durationMillis) {
        shootStrategy = strategy;
        powerUpRemainingMillis = Math.max(0, durationMillis);
        if (powerUpRemainingMillis == 0) cleanup();
    }

    /** 只消耗正在游戏的时间；暂停时不调用。 */
    // 只扣除正在游戏的时间，倒计时结束后恢复普通弹道。
    public void updatePowerUp(int elapsedMillis) {
        if (powerUpRemainingMillis <= 0) return;
        powerUpRemainingMillis = Math.max(0, powerUpRemainingMillis - elapsedMillis);
        if (powerUpRemainingMillis == 0) cleanup();
    }

    // 清空强化计时并恢复普通策略，游戏结束也会调用。
    public void cleanup() {
        powerUpRemainingMillis = 0;
        shootStrategy = normalStrategy;
    }

    // 英雄机不自动前进，位置由触摸输入经 GameCore.moveHeroTo 控制。
    @Override
    public void forward() {
    }


    /**
     * 增加血量（不超过最大血量）
     * @param increase 增加的血量值
     */

    // 英雄机有效时回血，结果不超过最大血量。
    public void increaseHp(int increase) {
        if (!notValid()) hp = Math.min(maxHp, hp + increase);
    }
}
