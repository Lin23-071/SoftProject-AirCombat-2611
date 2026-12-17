package edu.hitsz.aircraftwar2026.ranking;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import edu.hitsz.aircraftwar2026.cloud.CloudUploads;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 保留正在保存的一局：旋转页面不启动第二次保存，也不丢失失败重试的 ID。 */
public final class ScoreEntryViewModel extends AndroidViewModel {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private Integer score;
    private String difficulty, recordId, name = "";
    private long playedAt;
    private boolean busy, saved, failed;
    public ScoreEntryViewModel(Application application) { super(application); }
    public LiveData<Integer> changes() { return changes; }
    public void initialize(int value, String mode, String id, long time, String restoredName) {
        if (score != null) return;
        score = value;
        difficulty = mode;
        recordId = id == null ? UUID.randomUUID().toString() : id;
        playedAt = time;
        name = restoredName == null ? "" : restoredName;
    }
    public void save(String value) {
        if (busy || saved || score == null) return;
        name = value.trim();
        RankRecord record = new RankRecord(recordId, name, score, difficulty, playedAt);
        busy = true;
        failed = false;
        notifyChanged();
        executor.execute(() -> {
            boolean success;
            try { success = RankingStores.open(getApplication()).addScore(record); }
            catch (Exception error) { Log.e("ScoreEntry", "Save failed", error); success = false; }
            final boolean result = success;
            main.post(() -> {
                busy = false;
                saved = result;
                failed = !result;
                if (result) {
                    try { CloudUploads.get(getApplication()).uploadIfEnabled(record); }
                    catch (RuntimeException error) {
                        Log.w("ScoreEntry", "Cloud upload did not start; local score retained", error);
                    }
                }
                notifyChanged();
            });
        });
    }
    private void notifyChanged() { changes.setValue(changes.getValue() + 1); }
    public Integer score() { return score; }
    public String recordId() { return recordId; }
    public long playedAt() { return playedAt; }
    public String name() { return name; }
    public void setName(String value) { name = value; }
    public boolean busy() { return busy; }
    public boolean saved() { return saved; }
    public boolean failed() { return failed; }
    @Override protected void onCleared() { executor.shutdown(); }
}
