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

// 职责：单机游戏页的协调者：接收参数、连接 MySurfaceView 和音频模块，通过主线程 Handler 接收结束消息，再录名并调用成绩保存流程。游戏规则不在本类实现。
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
        // UI 主线程接收游戏结束消息，保存最终分数并在页面可见时显示录名弹窗。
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

    // 接收 Intent 的难度及音乐开关，初始化游戏视图、音频与成绩 ViewModel，绑定结束通知。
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

    // 恢复游戏和前台音频，并补显示之前延迟的结束弹窗或保存后跳转。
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

    // 暂停游戏和音频，禁止后台弹窗或页面跳转。
    @Override
    protected void onPause() {
        isResumed = false;
        gameView.setPaused(true);
        music.pauseForBackground();
        super.onPause();
    }

    // 只有页面已恢复且本局结束才显示录名弹窗；复用 ViewModel 状态，不重复创建本局成绩。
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

    // 职责：录名保存监听：验证姓名后交给 ScoreEntryViewModel；具体保存不在 UI 点击回调内执行。
    private class SaveClickListener implements View.OnClickListener {
        // 录名保存监听：验证姓名后交给 ScoreEntryViewModel；具体保存不在 UI 点击回调内执行。
        @Override public void onClick(View view) {
            String name = nameInput.getText().toString().trim();
            if (name.isEmpty()) { nameInput.setError(getString(R.string.rank_name_required)); return; }
            nameInput.setError(null);
            scoreEntry.save(name);
        }
    }

    // 把保存中、失败和成功状态反映到录名弹窗，阻止重复保存。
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

    // 本地成绩成功保存后进入对应难度的排行榜，并防止重复跳转。
    private void openRankingIfSaved() {
        if (!isResumed || destroyed || rankingOpened || !scoreEntry.saved()) return;
        rankingOpened = true;
        Intent intent = new Intent(this, RankingActivity.class);
        intent.putExtra(RankingActivity.EXTRA_DIFFICULTY, difficulty);
        startActivity(intent);
        finish();
    }

    // 把当前姓名等需要恢复的页面状态保存下来。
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

    // 移除游戏回调与 Handler 消息，释放音频并清理弹窗，避免旧页面被异步回调引用。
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
