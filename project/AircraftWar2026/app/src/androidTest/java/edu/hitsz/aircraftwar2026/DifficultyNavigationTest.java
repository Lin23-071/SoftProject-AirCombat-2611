package edu.hitsz.aircraftwar2026;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicReference;
import java.lang.reflect.Field;
import edu.hitsz.application.GameCore;

@RunWith(AndroidJUnit4.class)
public class DifficultyNavigationTest {
    @Test
    public void buttonsSendDifficultyAndMusicSetting() {
        try (ActivityScenario<DifficultyActivity> scenario =
                     ActivityScenario.launch(DifficultyActivity.class)) {
            checkGame(R.id.button_easy, "easy", true);
            pressBack();
            onView(withId(R.id.switch_music)).perform(click());
            checkGame(R.id.button_normal, "normal", false);
            pressBack();
            checkGame(R.id.button_hard, "hard", false);
        }
    }

    private void checkGame(int buttonId, String difficulty, boolean musicOn) {
        onView(withId(buttonId)).perform(click());
        AtomicReference<Activity> current = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Collection<Activity> resumed = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED);
            for (Activity activity : resumed) {
                if (activity instanceof MainActivity) current.set(activity);
            }
        });
        Activity game = current.get();
        assertNotNull(game);
        assertEquals(difficulty, game.getIntent().getStringExtra("difficulty"));
        if (musicOn) {
            assertTrue(game.getIntent().getBooleanExtra("music_on", false));
        } else {
            assertFalse(game.getIntent().getBooleanExtra("music_on", true));
        }
    }

    @Test
    public void gameOverShowsScoreAndReturnsToSelection() throws Exception {
        try (ActivityScenario<DifficultyActivity> scenario =
                     ActivityScenario.launch(DifficultyActivity.class)) {
            checkGame(R.id.button_easy, "easy", true);
            AtomicReference<MainActivity> current = new AtomicReference<>();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                for (Activity activity : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    if (activity instanceof MainActivity) current.set((MainActivity) activity);
                }
            });
            MySurfaceView view = current.get().findViewById(R.id.game_view);
            Field gameField = MySurfaceView.class.getDeclaredField("game");
            Field lockField = MySurfaceView.class.getDeclaredField("stateLock");
            gameField.setAccessible(true);
            lockField.setAccessible(true);
            GameCore game = null;
            for (int attempt = 0; attempt < 100 && game == null; attempt++) {
                synchronized (lockField.get(view)) {
                    game = (GameCore) gameField.get(view);
                    if (game != null) game.heroAircraft.decreaseHp(Integer.MAX_VALUE);
                }
                if (game == null) Thread.sleep(50);
            }
            assertNotNull(game);
            // 游戏线程按帧更新，等它发出游戏结束消息。
            Thread.sleep(300);
            onView(withText(R.string.game_over)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withText(R.string.return_to_difficulty)).inRoot(isDialog()).perform(click());
            onView(withId(R.id.button_easy)).check(matches(isDisplayed()));
        }
    }
}
