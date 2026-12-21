package edu.hitsz.aircraftwar2026.cloud;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import java.io.IOException;
import edu.hitsz.aircraftwar2026.network.CloudEndpoint;
import edu.hitsz.aircraftwar2026.network.CloudRankClient;
import edu.hitsz.aircraftwar2026.network.CloudUploadTracker;
import edu.hitsz.aircraftwar2026.ranking.RankRecord;

/** Application-owned uploads survive page navigation and never mutate local scores. */
// 职责：应用级上传协调者：串联设置、HTTP 客户端与上传状态，通过主线程 LiveData 通知页面；不持有 Activity，页面跳转不取消已经发出的上传。
public final class CloudUploads {
    private static CloudUploads instance;
    private final Context application;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final CloudRankClient client = new CloudRankClient();
    private final CloudUploadTracker tracker = new CloudUploadTracker();
    private final MutableLiveData<Long> changes = new MutableLiveData<>(0L);

    // 保存应用 Context，协调主线程状态与异步 HTTP；不保存 Activity 或具体页面控件。
    private CloudUploads(Context context) { application = context.getApplicationContext(); }
    // 获取应用级单例，使用应用 Context，让页面销毁后上传协调对象仍可安全工作。
    public static synchronized CloudUploads get(Context context) {
        if (instance == null) instance = new CloudUploads(context);
        return instance;
    }
    // 提供状态变化通知，页面观察后刷新上传按钮。
    public LiveData<Long> changes() { return changes; }
    // 按当前服务器源地址查询这条成绩的进程内上传状态。
    public CloudUploadTracker.State state(RankRecord record) {
        return tracker.state(CloudUploadTracker.key(CloudSettings.endpoint(application), record.getRecordId()));
    }
    // 只有开关打开才上传新保存成功的成绩，不扫描或批量补传历史记录。
    public void uploadIfEnabled(RankRecord record) {
        if (CloudSettings.automatic(application)) upload(record);
    }
    /** Called on the main thread, as are all tracker mutations and LiveData updates. */
    // 先登记尝试并通知上传中，再发 HTTP；失败保留本地记录，可用原 ID 重试。
    public void upload(RankRecord record) {
        CloudEndpoint endpoint = CloudSettings.endpoint(application);
        String key = CloudUploadTracker.key(endpoint, record.getRecordId());
        long token = tracker.begin(key);
        if (token == 0) return;
        changed();
        try {
            client.upload(endpoint, record, new CloudRankClient.Callback<Void>() {
            // HTTP 工作线程确认成功，交给 complete 回主线程写入上传状态。
            @Override public void onSuccess(Void ignored) { complete(true, null); }
            // HTTP 工作线程通知失败，交给 complete 统一记录并允许重试。
            @Override public void onFailure(IOException error) { complete(false, error); }
            // 把网络回调转到主线程，校验尝试 token 后改变状态并通知观察者。
            // 工作线程回调统一 post 到主线程后才修改 tracker 与 LiveData，状态表不由多线程同时写。
    private void complete(boolean success, IOException error) {
                main.post(() -> {
                    if (error != null) Log.w("CloudUpload", "Upload failed; local score retained", error);
                    if (tracker.complete(key, token, success)) changed();
                });
            }
            });
        } catch (RuntimeException error) {
            Log.w("CloudUpload", "Upload could not start; local score retained", error);
            if (tracker.complete(key, token, false)) changed();
        }
    }
    // 在主线程递增 LiveData 版本，驱动列表刷新，不重新生成本地成绩。
    private void changed() { changes.setValue(changes.getValue() + 1); }
}
