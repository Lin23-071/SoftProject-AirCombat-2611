package edu.hitsz.bullet;

/**
 * 英雄机子弹
 * @Author hitsz
 */
// 职责：英雄机子弹的数据类型。GameCore 将它放入 heroBullets，只检查它与敌机的碰撞。
public class HeroBullet extends BaseBullet {

    // 初始化我方子弹，其他位移与伤害行为复用 BaseBullet。
    public HeroBullet(int locationX, int locationY, int speedX, int speedY, int power) {
        super(locationX, locationY, speedX, speedY, power);
    }

}
