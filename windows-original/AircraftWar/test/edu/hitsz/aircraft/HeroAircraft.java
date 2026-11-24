package edu.hitsz.aircraft;

import edu.hitsz.bullet.EnemyBullet;
import edu.hitsz.prop.BloodProp;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

class HeroAircraftTest {

    private HeroAircraft hero;

    @BeforeEach
    void setUp() {
        hero = HeroAircraft.getInstance();
    }

    @Test
    @DisplayName("测试单例模式")
    void testSingleton() {
        HeroAircraft hero1 = HeroAircraft.getInstance();
        HeroAircraft hero2 = HeroAircraft.getInstance();
        assertSame(hero1, hero2);
    }

    @Test
    @DisplayName("测试扣血方法")
    void testDecreaseHp() {
        int initialHp = hero.getHp();
        hero.decreaseHp(100);
        assertEquals(initialHp - 100, hero.getHp());
    }

    @Test
    @DisplayName("测试加血方法")
    void testIncreaseHp() {
        hero.decreaseHp(500);
        int hpAfterDecrease = hero.getHp();

        hero.increaseHp(200);
        assertEquals(hpAfterDecrease + 200, hero.getHp());

        hero.increaseHp(10000);
        assertTrue(hero.getHp() <= 1000);
    }

    @Test
    @DisplayName("测试碰撞检测 - 应该碰撞")
    void testCrashShouldDetect() {
        EnemyBullet bullet = new EnemyBullet(
                hero.getLocationX(),
                hero.getLocationY(),
                0, 10, 20
        );
        assertTrue(hero.crash(bullet));
    }

    @Test
    @DisplayName("测试碰撞检测 - 不应该碰撞")
    void testCrashShouldNotDetect() {
        BloodProp prop = new BloodProp(
                hero.getLocationX() + 1000,
                hero.getLocationY() + 1000,
                0, 5
        );
        assertFalse(hero.crash(prop));
    }
}