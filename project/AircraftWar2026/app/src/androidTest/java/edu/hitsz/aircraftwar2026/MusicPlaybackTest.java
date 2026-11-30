package edu.hitsz.aircraftwar2026;

import static org.junit.Assert.assertFalse;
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

import edu.hitsz.aircraftwar2026.music.MusicManager;

@RunWith(AndroidJUnit4.class)
public class MusicPlaybackTest {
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
