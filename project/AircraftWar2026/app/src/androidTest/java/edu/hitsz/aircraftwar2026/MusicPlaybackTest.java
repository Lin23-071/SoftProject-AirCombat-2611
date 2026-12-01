package edu.hitsz.aircraftwar2026;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.media.MediaPlayer;
import android.content.Intent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import androidx.lifecycle.Lifecycle;

import edu.hitsz.aircraftwar2026.music.MusicManager;
import edu.hitsz.aircraftwar2026.music.AudioCue;
import edu.hitsz.application.GameCore;
import edu.hitsz.aircraft.HeroAircraft;
import edu.hitsz.strategy.ScatterShoot;

@RunWith(AndroidJUnit4.class)
public class MusicPlaybackTest {
    @Test
    public void gameBossEventSwitchesTrackAndPauseFreezesGameClock() throws Exception {
        Intent intent = new Intent(InstrumentationRegistry.getInstrumentation().getTargetContext(),
                MainActivity.class).putExtra("difficulty", "normal").putExtra("music_on", true);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
            AtomicReference<MySurfaceView> viewRef = new AtomicReference<>();
            AtomicReference<MusicManager> musicRef = new AtomicReference<>();
            Field musicField = MainActivity.class.getDeclaredField("music");
            Field gameField = MySurfaceView.class.getDeclaredField("game");
            Field lockField = MySurfaceView.class.getDeclaredField("stateLock");
            Field remainingField = HeroAircraft.class.getDeclaredField("powerUpRemainingMillis");
            musicField.setAccessible(true);
            gameField.setAccessible(true);
            lockField.setAccessible(true);
            remainingField.setAccessible(true);
            scenario.onActivity(activity -> {
                viewRef.set(activity.findViewById(R.id.game_view));
                try {
                    musicRef.set((MusicManager) musicField.get(activity));
                } catch (IllegalAccessException e) { throw new AssertionError(e); }
            });
            MySurfaceView view = viewRef.get();
            Object lock = lockField.get(view);
            GameCore game = null;
            for (int i = 0; i < 100 && game == null; i++) {
                synchronized (lock) {
                    game = (GameCore) gameField.get(view);
                    if (game != null) game.score = 500;
                }
                if (game == null) Thread.sleep(50);
            }
            assertNotNull("游戏循环未启动", game);
            AtomicBoolean bossStarted = new AtomicBoolean();
            for (int i = 0; i < 100 && !bossStarted.get(); i++) {
                scenario.onActivity(activity -> bossStarted.set(
                        player(musicRef.get(), "bossPlayer").isPlaying()));
                if (!bossStarted.get()) Thread.sleep(50);
            }
            assertTrue("达到 500 分后 Boss 事件没有启动音乐", bossStarted.get());
            AtomicInteger position = new AtomicInteger();
            scenario.onActivity(activity -> {
                assertFalse(player(musicRef.get(), "bgmPlayer").isPlaying());
                position.set(player(musicRef.get(), "bossPlayer").getCurrentPosition());
            });
            Thread.sleep(300);
            scenario.onActivity(activity -> assertTrue("Boss 曲目播放进度没有推进",
                    player(musicRef.get(), "bossPlayer").getCurrentPosition() > position.get()));
            synchronized (lock) {
                game.heroAircraft.activatePowerUp(new ScatterShoot(30, true), 10000);
            }
            scenario.moveToState(Lifecycle.State.STARTED);
            int remaining;
            synchronized (lock) { remaining = remainingField.getInt(game.heroAircraft); }
            Thread.sleep(250);
            synchronized (lock) {
                assertEquals("暂停后强化时间仍在减少", remaining,
                        remainingField.getInt(game.heroAircraft));
            }
            scenario.moveToState(Lifecycle.State.RESUMED);
            Thread.sleep(250);
            synchronized (lock) {
                assertTrue("恢复后游戏计时没有继续",
                        remainingField.getInt(game.heroAircraft) < remaining);
            }
        }
    }

    @Test
    public void bossMusicReplacesNormalAndMusicSwitchRestoresCorrectTrack() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            MusicManager manager = new MusicManager(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(), true);
            try {
                MediaPlayer normal = player(manager, "bgmPlayer");
                MediaPlayer boss = player(manager, "bossPlayer");
                manager.startBgm();
                manager.cue(AudioCue.BOSS_APPEAR);
                assertFalse("Boss 在场时普通 BGM 应暂停", normal.isPlaying());
                assertTrue("Boss BGM 应开始播放", boss.isPlaying());
                manager.setMusicOn(false);
                assertFalse(boss.isPlaying());
                manager.setMusicOn(true);
                assertTrue("重新打开音乐应恢复 Boss 曲目", boss.isPlaying());
                assertFalse(normal.isPlaying());
                manager.cue(AudioCue.BOSS_DEFEATED);
                assertFalse(boss.isPlaying());
                assertTrue("击败 Boss 后应恢复普通 BGM", normal.isPlaying());
            } finally {
                manager.release();
            }
        });
    }

    @Test
    public void backgroundEventsAndGameOverNeverRestartMusicUnexpectedly() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            MusicManager manager = new MusicManager(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(), true);
            try {
                MediaPlayer normal = player(manager, "bgmPlayer");
                MediaPlayer boss = player(manager, "bossPlayer");
                manager.startBgm();
                manager.pauseForBackground();
                manager.cue(AudioCue.BOSS_APPEAR);
                assertFalse(normal.isPlaying());
                assertFalse("后台迟到的 Boss 事件不能播放音乐", boss.isPlaying());
                manager.resumeForForeground();
                assertTrue(boss.isPlaying());
                manager.pauseForBackground();
                manager.cue(AudioCue.BOSS_DEFEATED);
                assertFalse(normal.isPlaying());
                manager.resumeForForeground();
                assertTrue(normal.isPlaying());
                manager.cue(AudioCue.GAME_OVER);
                manager.pauseForBackground();
                manager.resumeForForeground();
                manager.setMusicOn(true);
                manager.cue(AudioCue.BOSS_APPEAR);
                assertFalse("游戏结束后不能再次恢复 BGM", normal.isPlaying());
                assertFalse(boss.isPlaying());
            } finally {
                manager.release();
                manager.release(); // 重复清理不崩溃。
                manager.cue(AudioCue.HIT); // 释放后迟到的事件被忽略。
            }
        });
    }

    private MediaPlayer player(MusicManager manager, String name) {
        try {
            Field field = MusicManager.class.getDeclaredField(name);
            field.setAccessible(true);
            MediaPlayer player = (MediaPlayer) field.get(manager);
            assertNotNull(name + " 加载失败", player);
            return player;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    public void gameActivityStartsBackgroundMusic() throws Exception {
        Intent intent = new Intent(InstrumentationRegistry.getInstrumentation().getTargetContext(),
                MainActivity.class);
        intent.putExtra("music_on", true);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(intent)) {
            AtomicReference<MediaPlayer> playerRef = new AtomicReference<>();
            Field musicField = MainActivity.class.getDeclaredField("music");
            Field playerField = MusicManager.class.getDeclaredField("bgmPlayer");
            musicField.setAccessible(true);
            playerField.setAccessible(true);
            scenario.onActivity(activity -> {
                try {
                    playerRef.set((MediaPlayer) playerField.get(musicField.get(activity)));
                } catch (IllegalAccessException e) {
                    throw new AssertionError(e);
                }
            });
            assertNotNull("背景音乐加载失败", playerRef.get());
            assertTrue("游戏页面没有启动背景音乐", playerRef.get().isPlaying());
        }
    }

    @Test
    public void musicSwitchControlsBackgroundPlayer() throws Exception {
        AtomicReference<MusicManager> managerRef = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            MusicManager manager = new MusicManager(
                    InstrumentationRegistry.getInstrumentation().getTargetContext(), true);
            managerRef.set(manager);
            manager.startBgm();
        });
        MusicManager manager = managerRef.get();
        try {
            Field field = MusicManager.class.getDeclaredField("bgmPlayer");
            field.setAccessible(true);
            MediaPlayer player = (MediaPlayer) field.get(manager);
            assertNotNull("背景音乐加载失败", player);
            assertTrue("打开开关后背景音乐没有开始播放", player.isPlaying());
            InstrumentationRegistry.getInstrumentation().runOnMainSync(
                    () -> manager.setMusicOn(false));
            assertFalse("关闭开关后背景音乐仍在播放", player.isPlaying());
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(manager::release);
        }
    }
}
