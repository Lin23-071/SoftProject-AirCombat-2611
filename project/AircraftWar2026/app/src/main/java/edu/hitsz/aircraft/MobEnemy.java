package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;




/**
 * 普通敌机
 * 不可射击、不掉落道具
 * @author hitsz
 */

public class MobEnemy extends AbstractEnemy {

    public MobEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootStrategy = null;

        setFreezeDurationMillis(Integer.MAX_VALUE);
    }

    @Override
    public void forward() {
        super.forward();
        // 判定 y 轴向下飞行出界
        if (locationY >= GameBounds.HEIGHT) {
            vanish();
        }
    }

    @Override
    public String dropProp() {
        return null;
    }
}
