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
// 职责：云榜 HTTP 传输层：共享 OkHttp，异步 GET 查询或 POST 上传，检查 HTTP 状态、响应大小与 JSON。回调在工作线程，页面通过 Handler 更新 UI。
public final class CloudRankClient {
    // 职责：异步 HTTP 结果接口：成功携带已经解码的数据，失败携带异常；调用方负责切 UI 线程。
    public interface Callback<T> {
        // 工作线程回调：传入已经通过校验的数据，UI 使用方仍需 post 到主线程。
        void onSuccess(T value);
        // 工作线程回调：包含网络、HTTP 状态或内容校验失败，不能当空榜成功处理。
        void onFailure(IOException error);
    }

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    // 全应用复用连接池与线程资源；连接、读写、整体调用各自有时限，不跟随任意重定向。
    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS).callTimeout(15, TimeUnit.SECONDS)
            .followRedirects(false).followSslRedirects(false).build();

    // 异步 GET 指定难度的云榜；期望 HTTP 200，并让 CloudRankCodec 校验数据。
    public Call list(CloudEndpoint endpoint, String difficulty, Callback<List<RankRecord>> callback) {
        Request request = new Request.Builder().url(endpoint.listUrl(difficulty)).get().build();
        return execute(request, 200, callback, body -> CloudRankCodec.decodeRanks(body, difficulty));
    }

    // 异步 POST 原本地成绩，沿用 record_id；服务器新增 201 或同 ID 重试 200 都须通过业务确认。
    public Call upload(CloudEndpoint endpoint, RankRecord record, Callback<Void> callback) {
        Request request = new Request.Builder().url(endpoint.uploadUrl())
                .post(RequestBody.create(CloudRankCodec.encodeRecord(record), JSON)).build();
        return execute(request, 201, callback, body -> {
            CloudRankCodec.checkUploadReply(body, record.getRecordId());
            return null;
        });
    }

    // 响应解码函数：查询返回成绩列表，上传检查确认后返回 Void。
    private interface Decoder<T> { T decode(String body); }

    // 公共 HTTP 流程：expected 表示成功状态，decoder 将响应文本转成此次操作需要的数据类型。
    private <T> Call execute(Request request, int expected, Callback<T> callback, Decoder<T> decoder) {
        Call call = HTTP.newCall(request);
        // enqueue 异步执行网络请求；返回 Call 给页面，用于取消已经过时的查询。
        call.enqueue(new okhttp3.Callback() {
            // OkHttp 工作线程报告网络失败；调用方自行切回主线程处理页面状态。
            @Override public void onFailure(Call failed, IOException error) {
                callback.onFailure(error);
            }

            // OkHttp 工作线程处理响应；先验证并解码，关闭响应资源后再交付结果。
            @Override public void onResponse(Call completed, Response response) {
                T value;
                try (Response closed = response) {
                    if (closed.code() != expected && !(expected == 201 && closed.code() == 200)) {
                        throw new IOException("Unexpected HTTP status: " + closed.code());
                    }
                    ResponseBody body = closed.body();
                    if (body == null) throw new IOException("Empty response body");
                    // 云榜最多 20 条，响应应较小；先限制为 1 MiB，再解析 JSON，避免无界读取。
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
