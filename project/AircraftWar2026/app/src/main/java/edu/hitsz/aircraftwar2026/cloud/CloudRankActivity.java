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
public final class CloudRankActivity extends AppCompatActivity {
    private EditText address;
    private CheckBox automatic;
    private TextView empty;
    private View retry;
    private RankAdapter adapter;
    private String difficulty;
    private final CloudRankClient client = new CloudRankClient();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Call loading;
    private int generation;
    private boolean destroyed;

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

    @Override protected void onResume() {
        super.onResume();
        loadRanks();
    }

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
            @Override public void onSuccess(List<RankRecord> records) {
                main.post(() -> {
                    if (destroyed || request != generation) return;
                    loading = null;
                    empty.setText(R.string.cloud_empty);
                    adapter.replaceRecords(records);
                });
            }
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

    private class QueryClickListener implements View.OnClickListener {
        @Override public void onClick(View view) { loadRanks(); }
    }
    private class DifficultyChangedListener implements RadioGroup.OnCheckedChangeListener {
        @Override public void onCheckedChanged(RadioGroup group, int checkedId) {
            difficulty = checkedId == R.id.cloud_easy ? "easy"
                    : checkedId == R.id.cloud_hard ? "hard" : "normal";
            loadRanks();
        }
    }
    private class BackClickListener implements View.OnClickListener {
        @Override public void onClick(View view) { finish(); }
    }
    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        state.putString("difficulty", difficulty);
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() {
        destroyed = true;
        ++generation;
        if (loading != null) loading.cancel();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
