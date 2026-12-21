package edu.hitsz.aircraft;

import edu.hitsz.strategy.*;
import edu.hitsz.bullet.BaseBullet;
import edu.hitsz.basic.AbstractFlyingObject;
import edu.hitsz.basic.SpriteSize;

import java.util.Collections;
import java.util.List;

/**
 * 所有种类飞机的抽象父类
 * @author hitsz
 */

// 职责：飞机共同行为：血量、射击周期与射击策略。shoot 决定何时射击，具体弹道由 ShootStrategy 实现。
public abstract class AbstractAircraft extends AbstractFlyingObject {

    protected int maxHp;
    protected int hp;

    protected ShootStrategy shootStrategy;

    protected int shootCycle = 30;
    protected int shootCounter = 0;

    // 初始化飞行物属性与最大、当前血量，射击策略由具体飞机继续设置。
    public AbstractAircraft(int locationX, int locationY, int speedX, int speedY, int hp) {
        super(locationX, locationY, speedX, speedY);
        this.hp = hp;
        this.maxHp = hp;
    }

    // 扣除血量并在死亡时标记失效，外部再统一处理击杀与掉落。
    public void decreaseHp(int decrease){
        hp -= decrease;
        if(hp <= 0){
            hp=0;
            vanish();
        }
    }

    // 读取当前血量，用于结束判断或受击效果。
    public int getHp() {
        return hp;
    }

    // 按射击周期控制本帧是否发射，到时委托 shootStrategy 返回子弹。
    public List<BaseBullet> shoot() {

        shootCounter++;
        if (shootCounter < shootCycle) {
            return Collections.emptyList();
        }
        shootCounter = 0;

        if (shootStrategy == null) {
            return Collections.emptyList();
        }
        return shootStrategy.shoot(this.getLocationX(), this.getLocationY());
    }

}


