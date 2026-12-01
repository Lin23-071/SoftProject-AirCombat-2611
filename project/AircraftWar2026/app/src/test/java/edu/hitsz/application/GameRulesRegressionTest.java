package edu.hitsz.application;

import edu.hitsz.aircraft.*;
import edu.hitsz.basic.GameBounds;
import edu.hitsz.basic.SpriteSize;
import edu.hitsz.bullet.EnemyBullet;
import edu.hitsz.prop.BloodProp;
import edu.hitsz.prop.BombProp;
import edu.hitsz.strategy.RingShoot;
import edu.hitsz.strategy.ScatterShoot;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;

/** 复现迁移后真实的计分、死亡、边界与暂停计时问题。 */
public class GameRulesRegressionTest {
    @Before public void setUp() {
        GameBounds.set(512, 768);
        SpriteSize.put("HeroAircraft", 100, 83);
        SpriteSize.put("BossEnemy", 150, 120);
        SpriteSize.put("MobEnemy", 75, 50);
        SpriteSize.put("EnemyBullet", 10, 18);
        SpriteSize.put("BombProp", 33, 30);
        SpriteSize.put("BloodProp", 33, 30);
    }

    @Test public void bossRemainsFullyVisibleAndMovesBothWaysOnDifferentFields() {
        for (int fieldWidth : new int[]{320, 512, 900}) {
            GameBounds.set(fieldWidth, 768);
            BossEnemy boss = new BossEnemy(fieldWidth / 2, 100, 3, 0, 200, 500);
            boolean movedLeft = false, movedRight = false;
            for (int i = 0; i < 2000; i++) {
                int previous = boss.getLocationX();
                boss.forward();
                int x = boss.getLocationX();
                assertTrue(x >= 75 && x <= fieldWidth - 75);
                movedLeft |= x < previous;
                movedRight |= x > previous;
            }
            assertTrue(movedLeft && movedRight);
        }
    }

    @Test public void twoBombsPickedUpTogetherScoreEachEnemyOnlyOnce() {
        GameCore game = new GameCore("normal");
        game.moveHeroTo(200, 300);
        game.enemyAircrafts.add(new MobEnemy(100, 100, 0, 0, 30, 10));
        game.props.add(new BombProp(200, 300, 0, 0));
        game.props.add(new BombProp(200, 300, 0, 0));
        game.step();
        assertEquals(10, game.score);
        assertTrue(game.enemyAircrafts.isEmpty());
        assertTrue(game.props.isEmpty());
    }

    @Test public void bossHas500HealthAndSurvivesAScatterVolley() {
        for (String difficulty : new String[]{"normal", "hard"}) {
            GameCore game = new GameCore(difficulty);
            game.score = 500;
            game.step();
            BossEnemy boss = (BossEnemy) game.enemyAircrafts.get(0);
            assertEquals(500, boss.getHp());
            // 一轮散射三发全中为 90 伤害，Boss 仍可继续战斗。
            for (int i = 0; i < 3; i++) boss.decreaseHp(30);
            assertFalse(boss.notValid());
            assertEquals(410, boss.getHp());
        }
    }

    @Test public void lethalBulletCannotBeUndoneBySameFrameHealthPickup() {
        GameCore game = new GameCore("normal");
        game.moveHeroTo(200, 300);
        game.enemyBullets.add(new EnemyBullet(200, 290, 0, 10, 1000));
        game.props.add(new BloodProp(200, 300, 0, 0));
        game.step();
        assertTrue(game.gameOver);
        assertEquals(0, game.heroAircraft.getHp());
        assertTrue(game.heroAircraft.notValid());
        assertEquals(1, game.props.size());
    }

    @Test public void aircraftCollisionAlsoPreventsHealthPickup() {
        GameCore game = new GameCore("normal");
        game.moveHeroTo(200, 300);
        game.enemyAircrafts.add(new MobEnemy(200, 300, 0, 0, 30, 10));
        game.props.add(new BloodProp(200, 300, 0, 0));
        game.step();
        assertTrue(game.gameOver);
        assertEquals(0, game.heroAircraft.getHp());
    }

    @Test public void eliteProFreezeHalvesMovementThenRestoresAfterFiveGameSeconds() {
        EliteProEnemy enemy = new EliteProEnemy(100, 100, 3, 5, 150, 100);
        enemy.forward();
        enemy.forward();
        assertEquals(110, enemy.getLocationY()); // 未拾取冰冻时不减速。
        enemy.onFreeze();
        enemy.forward();
        enemy.forward();
        assertEquals(115, enemy.getLocationY());
        enemy.updateEffects(4960);
        assertTrue(enemy.isFrozen());
        enemy.updateEffects(40);
        assertFalse(enemy.isFrozen());
        enemy.forward();
        enemy.forward();
        assertEquals(125, enemy.getLocationY());
    }

    @Test public void ordinaryEnemyFreezesForItsConfiguredGameTime() {
        ElitePlusEnemy enemy = new ElitePlusEnemy(100, 100, 2, 5, 100, 60);
        enemy.onFreeze();
        enemy.updateEffects(2960);
        enemy.forward();
        assertEquals(100, enemy.getLocationY());
        enemy.updateEffects(40);
        enemy.forward();
        assertEquals(105, enemy.getLocationY());
    }

    @Test public void powerUpExpiresOnlyAfterTenSecondsOfGameUpdates() {
        HeroAircraft hero = new HeroAircraft();
        hero.activatePowerUp(new ScatterShoot(30, true), 10000);
        hero.updatePowerUp(9960);
        assertEquals(3, bulletsOnNextShot(hero));
        // 没有 updatePowerUp 调用就不消耗剩余时间，等同游戏暂停。
        assertEquals(3, bulletsOnNextShot(hero));
        hero.updatePowerUp(40);
        assertEquals(1, bulletsOnNextShot(hero));
    }

    @Test public void newPickupRefreshesDurationAndGameEndClearsPowerUp() {
        HeroAircraft hero = new HeroAircraft();
        hero.activatePowerUp(new ScatterShoot(30, true), 10000);
        hero.updatePowerUp(9000);
        hero.activatePowerUp(new RingShoot(30, 20, true), 10000);
        hero.updatePowerUp(1000);
        assertTrue(bulletsOnNextShot(hero) > 3);
        hero.cleanup();
        assertEquals(1, bulletsOnNextShot(hero));
    }

    private int bulletsOnNextShot(HeroAircraft hero) {
        int count = 0;
        for (int i = 0; i < 20; i++) count += hero.shoot().size();
        return count;
    }
}
