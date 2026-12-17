package edu.hitsz.aircraftwar2026.ranking;

import android.os.Bundle;
import android.content.Intent;
import android.content.res.Configuration;
import android.view.View;
import android.widget.ListView;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.appcompat.app.AlertDialog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowCompat;

import edu.hitsz.aircraftwar2026.R;
import edu.hitsz.aircraftwar2026.cloud.CloudRankActivity;
import edu.hitsz.aircraftwar2026.cloud.CloudUploads;
import edu.hitsz.aircraftwar2026.network.CloudUploadTracker;

/** 页面只依赖 RankingStore；不在 UI 中执行 SQL 或文件读写。 */
public class RankingActivity extends AppCompatActivity {
    public static final String EXTRA_DIFFICULTY = "difficulty";
    private String difficulty;
    private TextView emptyView;
    private RankAdapter adapter;
    private CloudUploads uploads;
    private View retry;
    private AlertDialog deleteDialog;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private int generation;
    private boolean destroyed, deleting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rank);
        boolean nightMode = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(!nightMode);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(!nightMode);
        difficulty = savedInstanceState == null
                ? getIntent().getStringExtra(EXTRA_DIFFICULTY)
                : savedInstanceState.getString(EXTRA_DIFFICULTY);
        if (!"easy".equals(difficulty) && !"hard".equals(difficulty)) difficulty = "normal";

        emptyView = findViewById(R.id.rank_empty);
        ListView listView = findViewById(R.id.rank_list);
        listView.setEmptyView(emptyView);
        uploads = CloudUploads.get(this);
        adapter = new RankAdapter(this, this::confirmDelete, new UploadActions());
        listView.setAdapter(adapter);
        uploads.changes().observe(this, ignored -> adapter.notifyDataSetChanged());
        findViewById(R.id.button_rank_cloud).setOnClickListener(new CloudClickListener());
        retry = findViewById(R.id.button_rank_retry);
        retry.setOnClickListener(new RetryClickListener());
        RadioGroup group = findViewById(R.id.rank_difficulty_group);
        int selectedId = "easy".equals(difficulty) ? R.id.rank_easy
                : "hard".equals(difficulty) ? R.id.rank_hard : R.id.rank_normal;
        group.check(selectedId);
        showEmptyState();
        group.setOnCheckedChangeListener(new DifficultyChangedListener());
        findViewById(R.id.button_rank_back).setOnClickListener(new BackClickListener());

        View container = findViewById(R.id.rank_container);
        int padding = container.getPaddingLeft();
        ViewCompat.setOnApplyWindowInsetsListener(container, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(padding + bars.left, padding + bars.top,
                    padding + bars.right, padding + bars.bottom);
            return insets;
        });
    }

    private void showEmptyState() {
        int message = "easy".equals(difficulty) ? R.string.rank_empty_easy
                : "hard".equals(difficulty) ? R.string.rank_empty_hard : R.string.rank_empty_normal;
        emptyView.setText(message);
    }

    @Override protected void onResume() {
        super.onResume();
        loadRanks();
    }

    private void loadRanks() {
        int request = ++generation;
        String mode = difficulty;
        adapter.replaceRecords(Collections.emptyList());
        adapter.setBusy(true);
        emptyView.setText(R.string.rank_loading);
        retry.setVisibility(View.GONE);
        executor.execute(() -> {
            List<RankRecord> result = null;
            try {
                List<RankRecord> loaded = RankingStores.open(getApplicationContext()).getAllScores(mode);
                if (loaded == null) throw new IllegalStateException("Null ranking result");
                result = new ArrayList<>();
                for (RankRecord record : loaded) {
                    if (mode.equals(record.getDifficulty())) result.add(record);
                }
            } catch (Exception error) { Log.e("Ranking", "Load failed", error); }
            final List<RankRecord> records = result;
            main.post(() -> {
                if (destroyed || request != generation) return;
                adapter.setBusy(deleting);
                if (records == null) {
                    emptyView.setText(R.string.rank_load_failed);
                    retry.setVisibility(View.VISIBLE);
                } else {
                    showEmptyState();
                    adapter.replaceRecords(records);
                }
            });
        });
    }

    private void confirmDelete(RankRecord record) {
        if (deleting || deleteDialog != null) return;
        deleteDialog = new AlertDialog.Builder(this)
                .setTitle(R.string.rank_delete_title)
                .setMessage(getString(R.string.rank_delete_message, record.getPlayerName(), record.getScore()))
                .setNegativeButton(R.string.rank_cancel, null)
                .setPositiveButton(R.string.rank_delete, (dialog, which) -> deleteRecord(record))
                .create();
        deleteDialog.setOnDismissListener(dialog -> deleteDialog = null);
        deleteDialog.show();
    }

    private void deleteRecord(RankRecord record) {
        deleting = true;
        adapter.setBusy(true);
        executor.execute(() -> {
            boolean success;
            try { success = RankingStores.open(getApplicationContext()).deleteScore(record.getRecordId()); }
            catch (Exception error) { Log.e("Ranking", "Delete failed", error); success = false; }
            final boolean deleted = success;
            main.post(() -> {
                if (destroyed) return;
                deleting = false;
                adapter.setBusy(false);
                if (deleted) loadRanks();
                else Toast.makeText(this, R.string.rank_delete_failed, Toast.LENGTH_LONG).show();
            });
        });
    }

    private class DifficultyChangedListener implements RadioGroup.OnCheckedChangeListener {
        @Override
        public void onCheckedChanged(RadioGroup group, int checkedId) {
            difficulty = checkedId == R.id.rank_easy ? "easy"
                    : checkedId == R.id.rank_hard ? "hard" : "normal";
            loadRanks();
        }
    }

    private class UploadActions implements RankAdapter.UploadActions {
        @Override public void upload(RankRecord record) { uploads.upload(record); }
        @Override public int label(RankRecord record) {
            switch (uploads.state(record)) {
                case UPLOADING: return R.string.cloud_uploading;
                case UPLOADED: return R.string.cloud_uploaded;
                case FAILED: return R.string.cloud_upload_retry;
                default: return R.string.cloud_upload;
            }
        }
        @Override public boolean enabled(RankRecord record) {
            CloudUploadTracker.State state = uploads.state(record);
            return state != CloudUploadTracker.State.UPLOADING
                    && state != CloudUploadTracker.State.UPLOADED;
        }
    }

    private class CloudClickListener implements View.OnClickListener {
        @Override public void onClick(View view) {
            startActivity(new Intent(RankingActivity.this, CloudRankActivity.class)
                    .putExtra(EXTRA_DIFFICULTY, difficulty));
        }
    }

    private class BackClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            finish();
        }
    }

    private class RetryClickListener implements View.OnClickListener {
        @Override public void onClick(View view) { loadRanks(); }
    }

    @Override protected void onDestroy() {
        destroyed = true;
        ++generation;
        executor.shutdown();
        main.removeCallbacksAndMessages(null);
        if (deleteDialog != null) deleteDialog.dismiss();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(EXTRA_DIFFICULTY, difficulty);
        super.onSaveInstanceState(outState);
    }
}
