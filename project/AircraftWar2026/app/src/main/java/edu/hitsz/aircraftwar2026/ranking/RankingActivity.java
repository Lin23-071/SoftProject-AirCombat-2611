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
// 职责：本地排行榜页面：按难度后台查询，主线程刷新列表；提供删除确认、结果反馈和单条成绩上传入口。录入成绩由游戏结束页与 ScoreEntryViewModel 完成。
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
    // 每轮查询递增版本；主线程只接受当前版本，快速切难度时旧结果不会覆盖新榜单。
    private int generation;
    private boolean destroyed, deleting;

    // 初始化静态排行榜布局、难度选择、适配器和上传状态观察，恢复上次页面选择。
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
        // 上传状态是应用级的；本地榜只观察后刷新按钮，不重复发出上传请求。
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

    // 统一显示空榜或错误等占位信息，与正常数据列表区分。
    private void showEmptyState() {
        int message = "easy".equals(difficulty) ? R.string.rank_empty_easy
                : "hard".equals(difficulty) ? R.string.rank_empty_hard : R.string.rank_empty_normal;
        emptyView.setText(message);
    }

    // 回到页面重新查询，使刚保存或删除的结果体现在榜单。
    @Override protected void onResume() {
        super.onResume();
        loadRanks();
    }

    // 后台通过 RankingStore 查询当前难度；主线程以 generation 过滤旧结果后刷新列表。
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

    // 弹出确认框并保留目标记录 ID，避免直接按可变列表位置删除。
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

    // 后台按稳定 recordId 删除本地记录，回主线程显示结果并重新查询；不删除云端成绩。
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

    // 职责：难度单选监听器，更新页面难度后重新加载对应排行榜。
    private class DifficultyChangedListener implements RadioGroup.OnCheckedChangeListener {
        // 切换难度并重新查询该难度的本地成绩。
        @Override
        public void onCheckedChanged(RadioGroup group, int checkedId) {
            difficulty = checkedId == R.id.rank_easy ? "easy"
                    : checkedId == R.id.rank_hard ? "hard" : "normal";
            loadRanks();
        }
    }

    // 职责：本地行的上传端口：提供按钮文字、可用性与上传动作，云榜不接此端口时隐藏按钮。
    private class UploadActions implements RankAdapter.UploadActions {
        // 把选中的原成绩交给 CloudUploads，适配器自身不执行网络请求。
        @Override public void upload(RankRecord record) { uploads.upload(record); }
        // 把上传状态转换为按钮文字，失败时提供重试入口。
        @Override public int label(RankRecord record) {
            switch (uploads.state(record)) {
                case UPLOADING: return R.string.cloud_uploading;
                case UPLOADED: return R.string.cloud_uploaded;
                case FAILED: return R.string.cloud_upload_retry;
                default: return R.string.cloud_upload;
            }
        }
        // 查询上传状态决定按钮可用性，避免上传中和成功后的重复发送。
        @Override public boolean enabled(RankRecord record) {
            CloudUploadTracker.State state = uploads.state(record);
            return state != CloudUploadTracker.State.UPLOADING
                    && state != CloudUploadTracker.State.UPLOADED;
        }
    }

    // 职责：打开云榜页面，并按当前页面信息传递需要的参数。
    private class CloudClickListener implements View.OnClickListener {
        // 打开云榜页面，并按当前页面信息传递需要的参数。
        @Override public void onClick(View view) {
            startActivity(new Intent(RankingActivity.this, CloudRankActivity.class)
                    .putExtra(EXTRA_DIFFICULTY, difficulty));
        }
    }

    // 职责：返回按钮监听：结束当前页面，由生命周期清理连接或其他页面资源。
    private class BackClickListener implements View.OnClickListener {
        // 返回按钮监听：结束当前页面，由生命周期清理连接或其他页面资源。
        @Override
        public void onClick(View view) {
            finish();
        }
    }

    // 职责：本地查询重试监听器，失败后重新走后台查询流程。
    private class RetryClickListener implements View.OnClickListener {
        // 按点击控件分派本页面动作，耗时部分委托后台流程。
        @Override public void onClick(View view) { loadRanks(); }
    }

    // 作废旧查询、关闭执行器并清理主线程回调和弹窗，旧数据不再更新已销毁页面。
    @Override protected void onDestroy() {
        destroyed = true;
        ++generation;
        executor.shutdown();
        main.removeCallbacksAndMessages(null);
        if (deleteDialog != null) deleteDialog.dismiss();
        super.onDestroy();
    }

    // 保存当前难度，页面重建后继续显示同一榜单。
    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(EXTRA_DIFFICULTY, difficulty);
        super.onSaveInstanceState(outState);
    }
}
