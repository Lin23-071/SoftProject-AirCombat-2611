package edu.hitsz.application;

import org.junit.Before;
import org.junit.Test;
import edu.hitsz.aircraft.MobEnemy;
import edu.hitsz.basic.GameBounds;
import edu.hitsz.basic.SpriteSize;
import edu.hitsz.bullet.HeroBullet;
import edu.hitsz.bullet.EnemyBullet;
import static org.junit.Assert.*;

public class GameCoreTest {
    private GameCore game;

    @Before public void startGame() {
        GameBounds.set(512, 768);
        SpriteSize.put("MobEnemy", 75, 50);
        SpriteSize.put("HeroBullet", 10, 25);
        SpriteSize.put("EnemyBullet", 10, 18);
        SpriteSize.put("HeroAircraft", 100, 83);
        game = new GameCore("normal");
    }

    @Test public void oneBulletScoresOnlyOnce() {
        game.enemyAircrafts.add(new MobEnemy(100, 100, 0, 0, 30, 10));
        game.enemyAircrafts.add(new MobEnemy(100, 100, 0, 0, 30, 10));
        game.heroBullets.add(new HeroBullet(100, 110, 0, -10, 30));
        game.step();
        assertEquals(1, game.enemyAircrafts.size());
        assertTrue(game.heroBullets.isEmpty());
        assertEquals(10, game.score);
        game.step();
        assertEquals(10, game.score);
    }

    @Test public void nonfatalEnemyBulletHitsOnceAndPlayContinues() {
        game.moveHeroTo(200, 300);
        int hp = game.heroAircraft.getHp();
        game.enemyBullets.add(new EnemyBullet(200, 290, 0, 10, 20));
        game.step();
        assertTrue(game.enemyBullets.isEmpty());
        assertFalse(game.gameOver);
        game.moveHeroTo(100, 400);
        game.step();
        assertEquals(100, game.heroAircraft.getLocationX());
        assertEquals(hp - 20, game.heroAircraft.getHp());
    }

    @Test public void aircraftCanCollideBeforeFirstShot() {
        game.moveHeroTo(200, 300);
        game.enemyAircrafts.add(new MobEnemy(200, 300, 0, 0, 30, 10));
        game.step();
        assertTrue(game.gameOver);
        assertEquals(0, game.score);
        assertTrue(new GameCore("normal").heroAircraft.getHp() > 0);
    }

    @Test public void escapingObjectsDisappearWithoutScoring() {
        game.enemyAircrafts.add(new MobEnemy(100, 767, 0, 5, 30, 10));
        game.heroBullets.add(new HeroBullet(100, 2, 0, -10, 30));
        game.step();
        assertTrue(game.enemyAircrafts.isEmpty());
        assertTrue(game.heroBullets.isEmpty());
        assertEquals(0, game.score);
    }

    @Test public void wholeHeroStaysInsideField() {
        game.moveHeroTo(-5, -5);
        assertEquals(50, game.heroAircraft.getLocationX());
        assertEquals(42, game.heroAircraft.getLocationY());
        game.moveHeroTo(1000, 1000);
        assertEquals(462, game.heroAircraft.getLocationX());
        assertEquals(726, game.heroAircraft.getLocationY());
    }
}
