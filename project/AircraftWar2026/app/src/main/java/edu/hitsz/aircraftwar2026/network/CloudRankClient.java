package edu.hitsz.aircraftwar2026.network;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

import edu.hitsz.aircraftwar2026.ranking.RankRecord;
import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** Reuses one OkHttpClient; callbacks run off the UI thread like HTTPDemo. */
public final class CloudRankClient {
    public interface Callback<T> {
        void onSuccess(T value);
        void onFailure(IOException error);
    }

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS).callTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build();

    public Call list(CloudEndpoint endpoint, String difficulty, Callback<List<RankRecord>> callback) {
        Request request = new Request.Builder().url(endpoint.listUrl(difficulty)).get().build();
        return execute(request, 200, callback, body -> CloudRankCodec.decodeRanks(body, difficulty));
    }

    public Call upload(CloudEndpoint endpoint, RankRecord record, Callback<Void> callback) {
        Request request = new Request.Builder().url(endpoint.uploadUrl())
                .post(RequestBody.create(CloudRankCodec.encodeRecord(record), JSON)).build();
        return execute(request, 201, callback, body -> {
            CloudRankCodec.checkUploadReply(body, record.getRecordId());
            return null;
        });
    }

    private interface Decoder<T> { T decode(String body); }

    private <T> Call execute(Request request, int expected, Callback<T> callback, Decoder<T> decoder) {
        Call call = HTTP.newCall(request);
        call.enqueue(new okhttp3.Callback() {
            @Override public void onFailure(Call failed, IOException error) {
                callback.onFailure(error);
            }

            @Override public void onResponse(Call completed, Response response) {
                T value;
                try (Response closed = response) {
                    if (closed.code() != expected && !(expected == 201 && closed.code() == 200)) {
                        throw new IOException("Unexpected HTTP status: " + closed.code());
                    }
                    ResponseBody body = closed.body();
                    if (body == null) throw new IOException("Empty response body");
                    // Cloud top-20 replies are small. Bound reads before JSON parsing.
                    byte[] bytes;
                    try (ResponseBody limited = closed.peekBody(1_048_577)) {
                        bytes = limited.bytes();
                    }
                    if (bytes.length > 1_048_576) throw new IOException("Response body too large");
                    value = decoder.decode(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
                } catch (IOException | RuntimeException error) {
                    callback.onFailure(error instanceof IOException ? (IOException) error
                            : new IOException("Invalid cloud response", error));
                    return;
                }
                callback.onSuccess(value);
            }
        });
        return call;
    }
}
