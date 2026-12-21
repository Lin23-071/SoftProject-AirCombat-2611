package edu.hitsz.aircraftwar2026.online;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import edu.hitsz.aircraftwar2026.R;
import edu.hitsz.aircraftwar2026.network.MatchResult;
import edu.hitsz.aircraftwar2026.ranking.RankingActivity;
import edu.hitsz.aircraftwar2026.ranking.ScoreEntryViewModel;

/** Only opened for an accepted server RESULT. Reuses the existing local save path. */
// 职责：联机结算录名页面：只接收已验证的服务端结果，展示双方分数，复用 ScoreEntryViewModel 保存到本地，再进入本地榜。同一局与本机身份生成稳定记录 ID 防重。
public final class OnlineResultActivity extends AppCompatActivity {
    private ScoreEntryViewModel scoreEntry;
    private EditText nameInput;
    private String difficulty;
    private boolean resumed;
    private boolean rankingOpened;

    // 从已经接受 RESULT 的本局状态提取双方身份、分数与难度，构造结果页参数。
    public static Intent createIntent(Context context, OnlineMatchState state) {
        if (state.result() == null) throw new IllegalStateException("尚无有效结果");
        return new Intent(context, OnlineResultActivity.class)
                .putExtra("match_id", state.start.matchId)
                .putExtra("self_id", state.selfId)
                .putExtra("opponent_id", state.opponentId)
                .putExtra("self_score", state.localScore())
                .putExtra("opponent_score", state.opponentScore())
                .putExtra("winner_id", state.result().winnerId)
                .putExtra("difficulty", state.start.difficulty)
                .putExtra("played_at", System.currentTimeMillis());
    }

    // 验证传入结果，加载静态 XML；按本局 ID 与自己 ID 生成稳定记录 ID，并连接录名 ViewModel。
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent input = getIntent();
        String matchId = input.getStringExtra("match_id");
        String selfId = input.getStringExtra("self_id");
        String opponentId = input.getStringExtra("opponent_id");
        String winnerId = input.getStringExtra("winner_id");
        difficulty = input.getStringExtra("difficulty");
        int own = input.getIntExtra("self_score", -1);
        int other = input.getIntExtra("opponent_score", -1);
        long playedAt = input.getLongExtra("played_at", -1);
        try {
            Map<String, Integer> scores = new LinkedHashMap<>();
            scores.put(selfId, own);
            scores.put(opponentId, other);
            new MatchResult(matchId, scores, winnerId);
            if (!("easy".equals(difficulty) || "normal".equals(difficulty)
                    || "hard".equals(difficulty)) || playedAt < 0) {
                throw new IllegalArgumentException("无效结果参数");
            }
        } catch (IllegalArgumentException error) {
            finish();
            return;
        }
        setContentView(R.layout.activity_online_result);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.online_result_container),
                (view, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                    return insets;
                });
        int title = winnerId == null ? R.string.online_result_draw
                : selfId.equals(winnerId) ? R.string.online_result_win : R.string.online_result_loss;
        ((TextView) findViewById(R.id.text_online_result_title)).setText(title);
        ((TextView) findViewById(R.id.text_online_result_scores)).setText(
                getString(R.string.online_result_scores, own, other));
        scoreEntry = new ViewModelProvider(this).get(ScoreEntryViewModel.class);
        // 同一 matchId 与 selfId 确定同一 recordId；重建或重试不产生第二条本机成绩。
        String recordId = UUID.nameUUIDFromBytes((matchId + "\u0000" + selfId)
                .getBytes(StandardCharsets.UTF_8)).toString();
        scoreEntry.initialize(own, difficulty, recordId, playedAt, "");
        nameInput = findViewById(R.id.score_entry_name);
        nameInput.setText(scoreEntry.name());
        findViewById(R.id.button_online_save_score).setOnClickListener(new SaveClickListener());
        findViewById(R.id.button_online_result_back).setOnClickListener(new BackClickListener());
        // LiveData 观察跟随页面生命周期，保存完成后更新控件，并仅在前台跳转。
        scoreEntry.changes().observe(this, ignored -> {
            updateSaveState();
            openRankingIfSaved();
        });
        updateSaveState();
    }

    // 职责：录名保存监听：验证姓名后交给 ScoreEntryViewModel；具体保存不在 UI 点击回调内执行。
    private class SaveClickListener implements View.OnClickListener {
        // 录名保存监听：验证姓名后交给 ScoreEntryViewModel；具体保存不在 UI 点击回调内执行。
        @Override public void onClick(View view) {
            String name = nameInput.getText().toString().trim();
            if (name.isEmpty()) {
                nameInput.setError(getString(R.string.rank_name_required));
                return;
            }
            nameInput.setError(null);
            scoreEntry.save(name);
        }
    }

    // 职责：返回按钮监听：结束当前页面，由生命周期清理连接或其他页面资源。
    private class BackClickListener implements View.OnClickListener {
        // 返回按钮监听：结束当前页面，由生命周期清理连接或其他页面资源。
        @Override public void onClick(View view) { finish(); }
    }

    // 按 busy、saved、failed 更新输入框、保存按钮和错误提示，保存中不能重复提交。
    private void updateSaveState() {
        boolean busy = scoreEntry.busy();
        nameInput.setEnabled(!busy);
        findViewById(R.id.button_online_save_score).setEnabled(!busy && !scoreEntry.saved());
        ((TextView) findViewById(R.id.button_online_save_score)).setText(
                busy ? R.string.rank_saving : R.string.rank_save);
        findViewById(R.id.button_online_result_back).setEnabled(!busy);
        findViewById(R.id.score_entry_error).setVisibility(
                scoreEntry.failed() ? View.VISIBLE : View.GONE);
    }

    // 只有前台且本地保存成功才跳排行榜；rankingOpened 阻止重复观察通知造成多次跳转。
    private void openRankingIfSaved() {
        if (!resumed || isFinishing() || rankingOpened || scoreEntry == null || !scoreEntry.saved()) {
            return;
        }
        rankingOpened = true;
        startActivity(new Intent(this, RankingActivity.class)
                .putExtra(RankingActivity.EXTRA_DIFFICULTY, difficulty));
        finish();
    }

    // 恢复前台标记并补处理后台期间完成的保存结果。
    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        openRankingIfSaved();
    }

    // 停止前台跳转资格，避免后台弹出排行榜。
    @Override protected void onPause() {
        resumed = false;
        super.onPause();
    }

    // 页面重建前保留输入的姓名到 ViewModel。
    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        if (scoreEntry != null) scoreEntry.setName(nameInput.getText().toString());
        super.onSaveInstanceState(state);
    }
}
