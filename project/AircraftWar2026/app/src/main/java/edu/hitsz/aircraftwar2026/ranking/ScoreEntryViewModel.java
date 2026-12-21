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
// 职责：跨页面重建保存本局录名状态：封装 RankRecord、在后台发起本地保存，用 LiveData 通知页面。只有本地成功后才尝试可选云上传，云失败不撤销本地成功。
public final class ScoreEntryViewModel extends AndroidViewModel {
    // 单线程执行本地数据库或文件保存，避免 UI 线程被 I/O 阻塞。
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    // 保存结果回到主线程后才能 setValue 更新 LiveData，页面再决定弹窗和跳转。
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    private Integer score;
    private String difficulty, recordId, name = "";
    private long playedAt;
    // busy 防止重复提交；saved 仅代表本地成功；failed 控制本地保存重试提示。
    private boolean busy, saved, failed;
    // 继承 AndroidViewModel 持有 Application，后台保存不依赖某个 Activity 实例。
    public ScoreEntryViewModel(Application application) { super(application); }
    // 向页面提供 LiveData 状态通知，页面观察后更新录名控件和跳转。
    public LiveData<Integer> changes() { return changes; }
    // 只初始化一次本局分数、难度、记录 ID 与时间；重建页面不重新创建成绩身份。
    public void initialize(int value, String mode, String id, long time, String restoredName) {
        if (score != null) return;
        score = value;
        difficulty = mode;
        recordId = id == null ? UUID.randomUUID().toString() : id;
        playedAt = time;
        name = restoredName == null ? "" : restoredName;
    }
    // 修剪姓名并封装成绩，阻止重复保存，后台调用本地 RankingStore；页面先检查空姓名，数据对象再验证字段。成功后可选云上传。
    public void save(String value) {
        if (busy || saved || score == null) return;
        name = value.trim();
        RankRecord record = new RankRecord(recordId, name, score, difficulty, playedAt);
        busy = true;
        failed = false;
        notifyChanged();
        // 后台阶段：仅委托存储接口，不在这里持有 Activity 或直接修改控件。
        executor.execute(() -> {
            boolean success;
            try { success = RankingStores.open(getApplication()).addScore(record); }
            catch (Exception error) { Log.e("ScoreEntry", "Save failed", error); success = false; }
            final boolean result = success;
            // 主线程阶段：固定本地结果，再尝试可选云上传；云失败不覆盖 saved。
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
    // 递增状态通知版本，让观察页面重新读取 busy、saved、failed 等值。
    private void notifyChanged() { changes.setValue(changes.getValue() + 1); }
    // 读取本局最终分数。
    public Integer score() { return score; }
    // 读取本局稳定记录 ID，重试仍使用同一条记录身份。
    public String recordId() { return recordId; }
    // 读取本局记录时间，不在每次重试时生成新时间。
    public long playedAt() { return playedAt; }
    // 读取当前录入姓名以便恢复页面。
    public String name() { return name; }
    // 保存输入中的姓名，供页面重建使用。
    public void setName(String value) { name = value; }
    // 读取是否正在保存，用于禁用重复提交。
    public boolean busy() { return busy; }
    // 读取本地保存是否已成功；与云上传是否成功分开。
    public boolean saved() { return saved; }
    // 读取最近本地保存是否失败，用于显示重试提示。
    public boolean failed() { return failed; }
    // ViewModel 不再使用时关闭后台执行器。
    @Override protected void onCleared() { executor.shutdown(); }
}
