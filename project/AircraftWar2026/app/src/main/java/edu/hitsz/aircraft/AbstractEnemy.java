package edu.hitsz.aircraft;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.observer.EnemyObserver;

import java.util.Collections;
import java.util.List;

public abstract class AbstractEnemy extends AbstractAircraft implements EnemyObserver {

    protected int score;

    private boolean frozen = false;
    private int frozenRemainingMillis;
    private int freezeDurationMillis = 3000;
    private boolean slowWhenFrozen; // 王牌敌机冰冻时隔帧移动，其他敌机停止。
    private boolean skipSlowStep;

    public AbstractEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp);
        this.score = score;
    }

    public int getScore() {
        return score;
    }

    public abstract String dropProp();

    // AbstractEnemy.onBomb()
    @Override
    public void onBomb() {
        if (this.notValid()) return;

        if (this instanceof BossEnemy) {

            System.out.println("Boss 不受炸弹影响！");
            return;
        } else if (this instanceof EliteProEnemy) {
            // 王牌敌机：掉血（不是直接坠毁）
            int currentHp = this.getHp();
            int reduceHp = currentHp / 2;  // 假设掉一半血，可调整
            this.decreaseHp(reduceHp);
            System.out.println("王牌敌机被炸弹击中，扣除 " + reduceHp + " 血量，剩余：" + this.getHp());
            if (this.getHp() <= 0) {
                this.vanish();
            }
            return;
        } else {
            System.out.println(this.getClass().getSimpleName() + " 被炸弹摧毁！");
            this.hp = 0;
            this.vanish();
        }
    }

    protected void setFreezeDurationMillis(int duration) {
        freezeDurationMillis = duration;
    }

    protected void setFreezeSlowsMovement(boolean slow) {
        slowWhenFrozen = slow;
    }

    @Override
    public void onFreeze() {
        if (this.notValid()) return;

        if (this instanceof BossEnemy) {
            System.out.println("Boss 不受冰冻影响！");
            return;
        }

        frozen = true;
        frozenRemainingMillis = freezeDurationMillis;
        skipSlowStep = false;
    }

    /** 与英雄机强化共用游戏时间，避免暂停时计时继续或按错误帧率换算。 */
    public void updateEffects(int elapsedMillis) {
        if (!frozen) return;
        frozenRemainingMillis = Math.max(0, frozenRemainingMillis - elapsedMillis);
        if (frozenRemainingMillis == 0) frozen = false;
    }

    // 冰冻状态处理

    public boolean isFrozen() {
        return frozen;
    }

    @Override
    public void forward() {
        if (frozen) {
            if (!slowWhenFrozen) return;
            skipSlowStep = !skipSlowStep;
            if (skipSlowStep) return;
        }
        super.forward();
    }

    //重写 shoot 方法处理冰冻
    @Override
    public List<BaseBullet> shoot() {
        if (frozen && !slowWhenFrozen) {
            return Collections.emptyList();
        }
        return super.shoot();
    }
}
