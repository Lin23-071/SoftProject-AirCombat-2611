package edu.hitsz.aircraftwar2026.ranking;

import android.app.Activity;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import edu.hitsz.aircraftwar2026.MainActivity;
import edu.hitsz.aircraftwar2026.MySurfaceView;
import edu.hitsz.aircraftwar2026.R;
import edu.hitsz.application.GameCore;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

final class RankingTestSupport {
    static void await(BooleanSupplier check) throws Exception {
        for (int i = 0; i < 100; i++) {
            AtomicBoolean done = new AtomicBoolean();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> done.set(check.getAsBoolean()));
            if (done.get()) return;
            Thread.sleep(50);
        }
        throw new AssertionError("Timed out waiting for UI state");
    }
    static <T extends Activity> T resumed(Class<T> type) {
        for (Activity a : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)) {
            if (type.isInstance(a)) return type.cast(a);
        }
        return null;
    }
    static boolean textIs(int id, String text) {
        RankingActivity a = resumed(RankingActivity.class);
        return a != null && text.equals(((TextView) a.findViewById(id)).getText().toString());
    }
    static Object field(Object object, String name) {
        try { Field f = object.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(object); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    static AlertDialog dialog(MainActivity activity) {
        return (AlertDialog) field(activity, "gameOverDialog");
    }
    static void endGame() throws Exception {
        await(() -> {
            MainActivity a = resumed(MainActivity.class);
            if (a == null) return false;
            MySurfaceView view = a.findViewById(R.id.game_view);
            synchronized (field(view, "stateLock")) {
                GameCore game = (GameCore) field(view, "game");
                if (game == null) return false;
                game.score = 321;
                game.heroAircraft.decreaseHp(Integer.MAX_VALUE);
                return true;
            }
        });
        await(() -> {
            MainActivity a = resumed(MainActivity.class);
            return a != null && dialog(a) != null && dialog(a).isShowing();
        });
    }
}
