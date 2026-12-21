package edu.hitsz.aircraft;

import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.observer.EnemyObserver;

import java.util.Collections;
import java.util.List;

// 职责：敌机共同规则：击杀分值、掉落接口、炸弹与冰冻响应。被击毁后的计分和掉落由 GameCore 统一结算。
public abstract class AbstractEnemy extends AbstractAircraft implements EnemyObserver {

    protected int score;

    private boolean frozen = false;
    private int frozenRemainingMillis;
    private int freezeDurationMillis = 3000;
    private boolean slowWhenFrozen; // 王牌敌机冰冻时隔帧移动，其他敌机停止。
    private boolean skipSlowStep;

    // 在飞机基础属性之外保存击杀分值，供 GameCore 击毁后计分。
    public AbstractEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp);
        this.score = score;
    }

    // 读取击杀该敌机可获得的分数，实际加分由 GameCore 统一执行。
    public int getScore() {
        return score;
    }

    // 约定敌机死亡后的掉落类型，由具体敌机决定；没有掉落时返回 null。
    public abstract String dropProp();

    // AbstractEnemy.onBomb()
    // 响应炸弹通知：Boss 免疫、王牌扣血，其余符合条件的敌机失效。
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

    // 配置该敌机受到冰冻后的持续时间。
    protected void setFreezeDurationMillis(int duration) {
        freezeDurationMillis = duration;
    }

    // 配置冰冻是隔帧减速还是完全停住。
    protected void setFreezeSlowsMovement(boolean slow) {
        slowWhenFrozen = slow;
    }

    // 响应冰冻通知；Boss 免疫，其余敌机设置冰冻倒计时。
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
    // 用游戏时间递减冰冻时长，暂停不推进，归零后解除冰冻。
    public void updateEffects(int elapsedMillis) {
        if (!frozen) return;
        frozenRemainingMillis = Math.max(0, frozenRemainingMillis - elapsedMillis);
        if (frozenRemainingMillis == 0) frozen = false;
    }

    // 冰冻状态处理

    // 读取当前是否处于冰冻状态。
    public boolean isFrozen() {
        return frozen;
    }

    // 冰冻时按规则停住或隔帧移动，否则复用父类位移。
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
    // 完全冰冻时不发射，其他情况交给飞机基类的射击周期和策略。
    @Override
    public List<BaseBullet> shoot() {
        if (frozen && !slowWhenFrozen) {
            return Collections.emptyList();
        }
        return super.shoot();
    }
}
