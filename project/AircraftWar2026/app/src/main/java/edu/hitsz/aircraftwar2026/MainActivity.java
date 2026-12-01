package edu.hitsz.aircraftwar2026;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.view.View;
import edu.hitsz.aircraftwar2026.music.MusicManager;

public class MainActivity extends AppCompatActivity {
    private static final int GAME_OVER = 1;
    private Integer finalScore;
    private boolean isResumed;
    private AlertDialog gameOverDialog;
    private MusicManager music;
    private MySurfaceView gameView;
    private boolean startedMusic;
    private boolean destroyed;

    private final Handler gameHandler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(@NonNull Message message) {
            if (message.what == GAME_OVER) {
                finalScore = message.arg1;
                showGameOverIfReady();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String difficulty = getIntent().getStringExtra("difficulty");
        if (!"easy".equals(difficulty) && !"hard".equals(difficulty)) {
            difficulty = "normal";
        }
        setContentView(R.layout.activity_game);
        gameView = findViewById(R.id.game_view);
        gameView.setDifficulty(difficulty);
        music = new MusicManager(this, getIntent().getBooleanExtra("music_on", true));
        gameView.setAudioSink(cue -> gameHandler.post(() -> {
            if (!destroyed) music.cue(cue);
        }));
        gameView.setOnGameOverListener(score ->
                gameHandler.obtainMessage(GAME_OVER, score, 0).sendToTarget());
        View content = findViewById(R.id.game_container);
        ViewCompat.setOnApplyWindowInsetsListener(content, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumed = true;
        gameView.setPaused(false);
        if (!startedMusic) {
            music.startBgm();
            startedMusic = true;
        } else if (finalScore == null) {
            music.resumeForForeground();
        }
        showGameOverIfReady();
    }

    @Override
    protected void onPause() {
        isResumed = false;
        gameView.setPaused(true);
        music.pauseForBackground();
        super.onPause();
    }

    private void showGameOverIfReady() {
        if (!isResumed || finalScore == null || gameOverDialog != null
                || isFinishing() || isDestroyed()) {
            return;
        }
        gameOverDialog = new AlertDialog.Builder(this)
                .setTitle(R.string.game_over)
                .setMessage(getString(R.string.final_score, finalScore))
                .setPositiveButton(R.string.return_to_difficulty, (dialog, which) -> finish())
                .setCancelable(false)
                .show();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        gameView.setAudioSink(null);
        gameView.setOnGameOverListener(null);
        gameHandler.removeCallbacksAndMessages(null);
        music.release();
        if (gameOverDialog != null) gameOverDialog.dismiss();
        super.onDestroy();
    }
}
