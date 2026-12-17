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
public final class CloudUploads {
    private static CloudUploads instance;
    private final Context application;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final CloudRankClient client = new CloudRankClient();
    private final CloudUploadTracker tracker = new CloudUploadTracker();
    private final MutableLiveData<Long> changes = new MutableLiveData<>(0L);

    private CloudUploads(Context context) { application = context.getApplicationContext(); }
    public static synchronized CloudUploads get(Context context) {
        if (instance == null) instance = new CloudUploads(context);
        return instance;
    }
    public LiveData<Long> changes() { return changes; }
    public CloudUploadTracker.State state(RankRecord record) {
        return tracker.state(CloudUploadTracker.key(CloudSettings.endpoint(application), record.getRecordId()));
    }
    public void uploadIfEnabled(RankRecord record) {
        if (CloudSettings.automatic(application)) upload(record);
    }
    /** Called on the main thread, as are all tracker mutations and LiveData updates. */
    public void upload(RankRecord record) {
        CloudEndpoint endpoint = CloudSettings.endpoint(application);
        String key = CloudUploadTracker.key(endpoint, record.getRecordId());
        long token = tracker.begin(key);
        if (token == 0) return;
        changed();
        try {
            client.upload(endpoint, record, new CloudRankClient.Callback<Void>() {
            @Override public void onSuccess(Void ignored) { complete(true, null); }
            @Override public void onFailure(IOException error) { complete(false, error); }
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
    private void changed() { changes.setValue(changes.getValue() + 1); }
}
