package edu.hitsz.aircraft;

import edu.hitsz.application.Main;


/**
 * 普通敌机
 * 不可射击、不掉落道具
 * @author hitsz
 */

public class MobEnemy extends AbstractEnemy {

    public MobEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootStrategy = null;

        setFreezeDuration(Integer.MAX_VALUE);
    }

    @Override
    public void forward() {
        super.forward();
        // 判定 y 轴向下飞行出界
        if (locationY >= Main.WINDOW_HEIGHT) {
            vanish();
        }
    }

    @Override
    public String dropProp() {
        return null;
    }
}