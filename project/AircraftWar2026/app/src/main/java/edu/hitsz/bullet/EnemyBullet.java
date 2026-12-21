package edu.hitsz.bullet;

/**
 * 敌机子弹
 * @Author hitsz
 */
// 职责：敌机子弹的数据类型。GameCore 将它放入 enemyBullets，只检查它与英雄机的碰撞。
public class EnemyBullet extends BaseBullet {

    // 初始化敌方子弹，其他位移与伤害行为复用 BaseBullet。
    public EnemyBullet(int locationX, int locationY, int speedX, int speedY, int power) {
        super(locationX, locationY, speedX, speedY, power);
    }

}
