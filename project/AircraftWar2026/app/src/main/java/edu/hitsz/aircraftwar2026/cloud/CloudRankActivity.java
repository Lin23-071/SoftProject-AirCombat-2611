package edu.hitsz.aircraftwar2026.cloud;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import edu.hitsz.aircraftwar2026.R;
import edu.hitsz.aircraftwar2026.network.CloudEndpoint;
import edu.hitsz.aircraftwar2026.network.CloudRankClient;
import edu.hitsz.aircraftwar2026.ranking.RankAdapter;
import edu.hitsz.aircraftwar2026.ranking.RankRecord;
import okhttp3.Call;

/** Read-only remote ranking, kept separate from the local deletion page. */
// 职责：只读云排行榜页面：保存服务器设置、切换难度并异步查询，复用 RankAdapter 展示。取消旧查询并用 generation 防止旧响应覆盖新页面。
public final class CloudRankActivity extends AppCompatActivity {
    private EditText address;
    private CheckBox automatic;
    private TextView empty;
    private View retry;
    private RankAdapter adapter;
    private String difficulty;
    private final CloudRankClient client = new CloudRankClient();
    private final Handler main = new Handler(Looper.getMainLooper());
    // 当前页面的查询句柄；新查询或销毁时取消，上传任务则由应用级 CloudUploads 管理。
    private Call loading;
    // 查询版本号：取消可能与回调竞争，因此仍要检查版本和 destroyed。
    private int generation;
    private boolean destroyed;

    // 加载静态云榜布局，绑定地址设置、开关、难度和刷新入口；复用不带操作按钮的 RankAdapter。
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cloud_rank);
        difficulty = savedInstanceState == null ? getIntent().getStringExtra("difficulty")
                : savedInstanceState.getString("difficulty");
        if (!"easy".equals(difficulty) && !"hard".equals(difficulty)) difficulty = "normal";
        address = findViewById(R.id.input_cloud_address);
        address.setText(CloudSettings.endpoint(this).origin);
        automatic = findViewById(R.id.check_cloud_automatic);
        automatic.setChecked(CloudSettings.automatic(this));
        empty = findViewById(R.id.cloud_empty);
        retry = findViewById(R.id.button_cloud_retry);
        ListView list = findViewById(R.id.cloud_list);
        // 不提供删除或上传回调，所以云榜只展示数据，不会误操作本地库。
        adapter = new RankAdapter(this, null);
        list.setAdapter(adapter);
        list.setEmptyView(empty);
        RadioGroup group = findViewById(R.id.cloud_difficulty_group);
        group.check("easy".equals(difficulty) ? R.id.cloud_easy
                : "hard".equals(difficulty) ? R.id.cloud_hard : R.id.cloud_normal);
        group.setOnCheckedChangeListener(new DifficultyChangedListener());
        View.OnClickListener query = new QueryClickListener();
        findViewById(R.id.button_cloud_query).setOnClickListener(query);
        retry.setOnClickListener(query);
        findViewById(R.id.button_cloud_back).setOnClickListener(new BackClickListener());
        View root = findViewById(R.id.cloud_container);
        int padding = root.getPaddingLeft();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(padding + bars.left, padding + bars.top,
                    padding + bars.right, padding + bars.bottom);
            return insets;
        });
    }

    // 页面回到前台后按当前难度刷新云榜。
    @Override protected void onResume() {
        super.onResume();
        loadRanks();
    }

    // 验证并保存设置，取消旧请求并增加 generation；异步查询后只允许当前请求更新 UI。
    private void loadRanks() {
        int request = ++generation;
        if (loading != null) loading.cancel();
        adapter.replaceRecords(Collections.emptyList());
        retry.setVisibility(View.GONE);
        address.setError(null);
        CloudEndpoint endpoint;
        try { endpoint = CloudEndpoint.parse(address.getText().toString()); }
        catch (IllegalArgumentException error) {
            address.setError(getString(R.string.cloud_address_invalid));
            empty.setText(R.string.cloud_address_invalid);
            return;
        }
        CloudSettings.save(this, endpoint, automatic.isChecked());
        address.setText(endpoint.origin);
        String mode = difficulty;
        empty.setText(R.string.cloud_loading);
        loading = client.list(endpoint, mode, new CloudRankClient.Callback<List<RankRecord>>() {
            // 收到解析后的云榜，回主线程并检查页面与 generation，防止旧难度响应覆盖新列表。
            @Override public void onSuccess(List<RankRecord> records) {
                main.post(() -> {
                    if (destroyed || request != generation) return;
                    loading = null;
                    empty.setText(R.string.cloud_empty);
                    adapter.replaceRecords(records);
                });
            }
            // 查询失败后回主线程显示错误，不把错误当作成功的空排行榜。
            @Override public void onFailure(IOException error) {
                main.post(() -> {
                    if (destroyed || request != generation) return;
                    loading = null;
                    Log.w("CloudRanking", "Query failed", error);
                    empty.setText(R.string.cloud_load_failed);
                    retry.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    // 职责：查询和重试共用的监听器，按当前地址与难度重新发起 HTTP 查询。
    private class QueryClickListener implements View.OnClickListener {
        // 按点击控件分派本页面动作，耗时部分委托后台流程。
        @Override public void onClick(View view) { loadRanks(); }
    }
    // 职责：难度单选监听器，更新页面难度后重新加载对应排行榜。
    private class DifficultyChangedListener implements RadioGroup.OnCheckedChangeListener {
        // 难度单选发生变化后按新难度发起查询。
        @Override public void onCheckedChanged(RadioGroup group, int checkedId) {
            difficulty = checkedId == R.id.cloud_easy ? "easy"
                    : checkedId == R.id.cloud_hard ? "hard" : "normal";
            loadRanks();
        }
    }
    // 职责：返回按钮监听：结束当前页面，由生命周期清理连接或其他页面资源。
    private class BackClickListener implements View.OnClickListener {
        // 返回按钮监听：结束当前页面，由生命周期清理连接或其他页面资源。
        @Override public void onClick(View view) { finish(); }
    }
    // 保存当前页面选择供重建恢复。
    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        state.putString("difficulty", difficulty);
        super.onSaveInstanceState(state);
    }
    // 作废 generation 并取消页面持有的查询，清理待执行 UI 回调。
    @Override protected void onDestroy() {
        destroyed = true;
        ++generation;
        if (loading != null) loading.cancel();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
