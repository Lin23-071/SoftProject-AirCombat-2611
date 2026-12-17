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
public final class OnlineResultActivity extends AppCompatActivity {
    private ScoreEntryViewModel scoreEntry;
    private EditText nameInput;
    private String difficulty;
    private boolean resumed;
    private boolean rankingOpened;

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
        String recordId = UUID.nameUUIDFromBytes((matchId + "\u0000" + selfId)
                .getBytes(StandardCharsets.UTF_8)).toString();
        scoreEntry.initialize(own, difficulty, recordId, playedAt, "");
        nameInput = findViewById(R.id.score_entry_name);
        nameInput.setText(scoreEntry.name());
        findViewById(R.id.button_online_save_score).setOnClickListener(new SaveClickListener());
        findViewById(R.id.button_online_result_back).setOnClickListener(new BackClickListener());
        scoreEntry.changes().observe(this, ignored -> {
            updateSaveState();
            openRankingIfSaved();
        });
        updateSaveState();
    }

    private class SaveClickListener implements View.OnClickListener {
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

    private class BackClickListener implements View.OnClickListener {
        @Override public void onClick(View view) { finish(); }
    }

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

    private void openRankingIfSaved() {
        if (!resumed || isFinishing() || rankingOpened || scoreEntry == null || !scoreEntry.saved()) {
            return;
        }
        rankingOpened = true;
        startActivity(new Intent(this, RankingActivity.class)
                .putExtra(RankingActivity.EXTRA_DIFFICULTY, difficulty));
        finish();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        openRankingIfSaved();
    }

    @Override protected void onPause() {
        resumed = false;
        super.onPause();
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        if (scoreEntry != null) scoreEntry.setName(nameInput.getText().toString());
        super.onSaveInstanceState(state);
    }
}
