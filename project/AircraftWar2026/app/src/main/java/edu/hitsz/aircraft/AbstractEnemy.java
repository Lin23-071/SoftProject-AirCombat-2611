package edu.hitsz.aircraft;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.observer.EnemyObserver;

import java.util.Collections;
import java.util.List;

public abstract class AbstractEnemy extends AbstractAircraft implements EnemyObserver {

    protected int score;

    private boolean frozen = false;
    private int frozenRemainingFrames = 0;
    private int freezeDuration = 180;  // 默认3秒
    private boolean speedReduced = false;  // 是否减速（用于王牌敌机）

    private boolean bombDestroyed = false;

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

    protected void setFreezeDuration(int duration) {
        this.freezeDuration = duration;
    }

    protected void setSpeedReduced(boolean reduced) {
        this.speedReduced = reduced;
    }

    @Override
    public void onFreeze() {
        if (this.notValid()) return;

        if (this instanceof BossEnemy) {
            System.out.println("Boss 不受冰冻影响！");
            return;
        }

        if (this instanceof EliteProEnemy) {
            speedReduced = true;
            frozenRemainingFrames = freezeDuration;
            System.out.println("王牌敌机被冰冻，减速 " + (freezeDuration / 60) + " 秒！");
            return;
        }

        frozen = true;
        frozenRemainingFrames = freezeDuration;
        System.out.println(this.getClass().getSimpleName() + " 被冻结 " + (freezeDuration / 60) + " 秒！");
    }

    // 冰冻状态处理

    public boolean isFrozen() {
        return frozen;
    }

    @Override
    public void forward() {
        if (frozen) {
            frozenRemainingFrames--;
            if (frozenRemainingFrames <= 0) {
                frozen = false;
                System.out.println(this.getClass().getSimpleName() + " 解冻！");
            }
            return;
        }
        super.forward();
    }

    //重写 shoot 方法处理冰冻
    @Override
    public List<BaseBullet> shoot() {
        if (frozen) {
            return Collections.emptyList();
        }
        return super.shoot();
    }
}
