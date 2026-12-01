package edu.hitsz.application;

import edu.hitsz.aircraft.BossEnemy;
import edu.hitsz.aircraft.MobEnemy;
import edu.hitsz.basic.GameBounds;
import edu.hitsz.basic.SpriteSize;
import edu.hitsz.bullet.EnemyBullet;
import edu.hitsz.bullet.HeroBullet;
import edu.hitsz.prop.BloodProp;
import edu.hitsz.aircraftwar2026.music.AudioCue;
import edu.hitsz.aircraftwar2026.music.AudioSink;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/** 验证 GameCore 在正确的时机发音频事件；Sink 是纯 Java fake，不依赖 Android。 */
public class GameCoreAudioCueTest {
    private static final class RecordingSink implements AudioSink {
        final List<AudioCue> cues = new ArrayList<>();
        @Override public void cue(AudioCue cue) { cues.add(cue); }
    }

    private GameCore game;
    private RecordingSink sink;

    @Before public void setUp() {
        GameBounds.set(512, 768);
        SpriteSize.put("MobEnemy", 75, 50);
        SpriteSize.put("BossEnemy", 150, 120);
        SpriteSize.put("HeroBullet", 10, 25);
        SpriteSize.put("EnemyBullet", 10, 18);
        SpriteSize.put("HeroAircraft", 100, 83);
        SpriteSize.put("BloodProp", 33, 30);
        game = new GameCore("normal");
        sink = new RecordingSink();
        game.setAudioSink(sink);
    }

    @Test public void enemyKillEmitsExplosion() {
        game.enemyAircrafts.add(new MobEnemy(100, 100, 0, 0, 30, 10));
        game.heroBullets.add(new HeroBullet(100, 110, 0, -10, 30));
        game.step();
        assertTrue(sink.cues.contains(AudioCue.EXPLOSION));
    }

    @Test public void heroHitEmitsHit() {
        game.moveHeroTo(200, 300);
        game.enemyBullets.add(new EnemyBullet(200, 290, 0, 10, 20));
        game.step();
        assertEquals(Collections.singletonList(AudioCue.HIT), sink.cues);
    }

    @Test public void enemyHitWithoutDestructionEmitsHit() {
        game.enemyAircrafts.add(new MobEnemy(100, 100, 0, 0, 60, 10));
        game.heroBullets.add(new HeroBullet(100, 110, 0, -10, 30));
        game.step();
        assertEquals(Collections.singletonList(AudioCue.HIT), sink.cues);
        assertEquals(1, game.enemyAircrafts.size());
    }

    @Test public void pickupEmitsSupplyAndRestoresHealth() {
        game.moveHeroTo(200, 300);
        game.heroAircraft.decreaseHp(50);
        int hp = game.heroAircraft.getHp();
        game.props.add(new BloodProp(200, 300, 0, 0));
        game.step();
        assertEquals(hp + 30, game.heroAircraft.getHp());
        assertEquals(Collections.singletonList(AudioCue.SUPPLY), sink.cues);
        assertTrue(game.props.isEmpty());
    }

    @Test public void bossLifecycleEmitsAppearThenDefeat() {
        game.score = 500;
        game.step();
        assertTrue(sink.cues.contains(AudioCue.BOSS_APPEAR));

        BossEnemy boss = null;
        for (edu.hitsz.aircraft.AbstractAircraft e : game.enemyAircrafts) {
            if (e instanceof BossEnemy) { boss = (BossEnemy) e; break; }
        }
        assertNotNull("Boss 应已生成", boss);
        sink.cues.clear();
        game.heroBullets.add(new HeroBullet(boss.getLocationX(), boss.getLocationY(),
                0, 0, 100000));
        game.step();
        assertTrue(sink.cues.contains(AudioCue.EXPLOSION));
        assertTrue(sink.cues.contains(AudioCue.BOSS_DEFEATED));
    }

    @Test public void gameOverEmitsExactlyOnce() {
        game.moveHeroTo(200, 300);
        game.enemyAircrafts.add(new MobEnemy(200, 300, 0, 0, 30, 10));
        game.step();
        assertTrue(game.gameOver);
        assertEquals(Collections.singletonList(AudioCue.GAME_OVER), sink.cues);
        int count = sink.cues.size();
        game.step();
        assertEquals("gameOver 后 step 不再发事件", count, sink.cues.size());
    }

    @Test public void noSinkDoesNotBreakGame() {
        game.setAudioSink(null);
        game.enemyAircrafts.add(new MobEnemy(100, 100, 0, 0, 30, 10));
        game.heroBullets.add(new HeroBullet(100, 110, 0, -10, 30));
        game.step();
        assertEquals("无 sink 时击毁敌机仍正常计分", 10, game.score);
    }
}
