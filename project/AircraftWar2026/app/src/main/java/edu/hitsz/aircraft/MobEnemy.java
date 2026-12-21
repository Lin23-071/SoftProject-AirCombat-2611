package edu.hitsz.aircraft;

import edu.hitsz.basic.GameBounds;




/**
 * 普通敌机
 * 不可射击、不掉落道具
 * @author hitsz
 */

// 职责：普通敌机：配置自身属性和移动行为，提供击毁后的掉落结果。生成与计分仍由 GameCore 管理。
public class MobEnemy extends AbstractEnemy {

    // 初始化普通敌机的运动、血量、分值和射击配置。
    public MobEnemy(int locationX, int locationY, int speedX, int speedY, int hp, int score) {
        super(locationX, locationY, speedX, speedY, hp, score);

        this.shootStrategy = null;

        setFreezeDurationMillis(Integer.MAX_VALUE);
    }

    // 按本类的运动与边界规则推进；共同的冰冻限制由敌机基类处理。
    @Override
    public void forward() {
        super.forward();
        // 判定 y 轴向下飞行出界
        if (locationY >= GameBounds.HEIGHT) {
            vanish();
        }
    }

    // 返回本类击毁后可能掉落的道具类型；GameCore 根据返回值调用道具工厂。
    @Override
    public String dropProp() {
        return null;
    }
}
