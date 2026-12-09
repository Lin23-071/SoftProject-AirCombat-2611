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
import android.content.Intent;
import android.widget.EditText;
import android.widget.TextView;
import androidx.lifecycle.ViewModelProvider;
import edu.hitsz.aircraftwar2026.ranking.RankingActivity;
import edu.hitsz.aircraftwar2026.ranking.ScoreEntryViewModel;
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
    private String difficulty;
    private ScoreEntryViewModel scoreEntry;
    private EditText nameInput;
    private boolean rankingOpened;

    private final Handler gameHandler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(@NonNull Message message) {
            if (message.what == GAME_OVER && finalScore == null) {
                finalScore = message.arg1;
                scoreEntry.initialize(finalScore, difficulty, null, System.currentTimeMillis(), "");
                gameView.setPaused(true);
                showGameOverIfReady();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        difficulty = getIntent().getStringExtra("difficulty");
        if (!"easy".equals(difficulty) && !"hard".equals(difficulty)) {
            difficulty = "normal";
        }
        setContentView(R.layout.activity_game);
        gameView = findViewById(R.id.game_view);
        gameView.setDifficulty(difficulty);
        music = new MusicManager(this, getIntent().getBooleanExtra("music_on", true));
        scoreEntry = new ViewModelProvider(this).get(ScoreEntryViewModel.class);
        if (savedInstanceState != null && savedInstanceState.containsKey("finalScore")) {
            scoreEntry.initialize(savedInstanceState.getInt("finalScore"), difficulty,
                    savedInstanceState.getString("recordId"), savedInstanceState.getLong("playedAt"),
                    savedInstanceState.getString("playerName", ""));
        }
        finalScore = scoreEntry.score();
        scoreEntry.changes().observe(this, ignored -> {
            updateSaveState();
            openRankingIfSaved();
        });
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
        gameView.setPaused(finalScore != null);
        if (!startedMusic && finalScore == null) {
            music.startBgm();
            startedMusic = true;
        } else if (finalScore == null) {
            music.resumeForForeground();
        }
        showGameOverIfReady();
        openRankingIfSaved();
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
                .setView(R.layout.dialog_score_entry)
                .setPositiveButton(R.string.rank_save, null)
                .setNegativeButton(R.string.return_to_difficulty, (dialog, which) -> finish())
                .setCancelable(false)
                .show();
        ((TextView) gameOverDialog.findViewById(R.id.score_entry_result))
                .setText(getString(R.string.final_score, finalScore));
        nameInput = gameOverDialog.findViewById(R.id.score_entry_name);
        nameInput.setText(scoreEntry.name());
        gameOverDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new SaveClickListener());
        updateSaveState();
    }

    private class SaveClickListener implements View.OnClickListener {
        @Override public void onClick(View view) {
            String name = nameInput.getText().toString().trim();
            if (name.isEmpty()) { nameInput.setError(getString(R.string.rank_name_required)); return; }
            nameInput.setError(null);
            scoreEntry.save(name);
        }
    }

    private void updateSaveState() {
        if (gameOverDialog == null) return;
        boolean busy = scoreEntry.busy();
        nameInput.setEnabled(!busy);
        gameOverDialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!busy);
        gameOverDialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setText(busy ? R.string.rank_saving : R.string.rank_save);
        gameOverDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(!busy);
        gameOverDialog.findViewById(R.id.score_entry_error)
                .setVisibility(scoreEntry.failed() ? View.VISIBLE : View.GONE);
    }

    private void openRankingIfSaved() {
        if (!isResumed || destroyed || rankingOpened || !scoreEntry.saved()) return;
        rankingOpened = true;
        Intent intent = new Intent(this, RankingActivity.class);
        intent.putExtra(RankingActivity.EXTRA_DIFFICULTY, difficulty);
        startActivity(intent);
        finish();
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        if (finalScore != null) {
            if (nameInput != null) scoreEntry.setName(nameInput.getText().toString());
            outState.putInt("finalScore", finalScore);
            outState.putString("recordId", scoreEntry.recordId());
            outState.putLong("playedAt", scoreEntry.playedAt());
            outState.putString("playerName", scoreEntry.name());
        }
        super.onSaveInstanceState(outState);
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
