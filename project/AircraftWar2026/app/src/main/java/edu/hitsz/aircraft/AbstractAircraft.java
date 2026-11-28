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

public abstract class AbstractAircraft extends AbstractFlyingObject {

    protected int maxHp;
    protected int hp;

    protected ShootStrategy shootStrategy;

    protected int shootCycle = 30;
    protected int shootCounter = 0;

    public AbstractAircraft(int locationX, int locationY, int speedX, int speedY, int hp) {
        super(locationX, locationY, speedX, speedY);
        this.hp = hp;
        this.maxHp = hp;
    }

    public void decreaseHp(int decrease){
        hp -= decrease;
        if(hp <= 0){
            hp=0;
            vanish();
        }
    }

    public int getHp() {
        return hp;
    }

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


