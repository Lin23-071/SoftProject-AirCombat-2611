package edu.hitsz.aircraftwar2026.network;

import com.google.gson.JsonParser;
import org.junit.After;
import org.junit.Test;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import edu.hitsz.aircraftwar2026.ranking.RankRecord;
import okhttp3.Call;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;
import static org.junit.Assert.*;

/** Real local HTTP requests through production OkHttp, without Android UI. */
public class CloudRankClientTest {
    private MockWebServer server;
    private final CloudRankClient client = new CloudRankClient();
    private CloudEndpoint start(int status, String body) throws IOException {
        return start(new MockResponse().setResponseCode(status).setBody(body));
    }
    private CloudEndpoint start(MockResponse response) throws IOException {
        server = new MockWebServer();
        server.enqueue(response);
        server.start();
        return CloudEndpoint.parse(server.url("/").toString());
    }
    @After public void stop() throws IOException { if (server != null) server.shutdown(); }
    private RankRecord record() { return new RankRecord("same-id", "卷", 12, "normal", 1234); }
    private static final class Await<T> implements CloudRankClient.Callback<T> {
        final CountDownLatch done = new CountDownLatch(1);
        volatile boolean success;
        volatile T value;
        volatile IOException error;
        @Override public void onSuccess(T value) { this.value = value; success = true; done.countDown(); }
        @Override public void onFailure(IOException error) { this.error = error; done.countDown(); }
        void await() throws InterruptedException { assertTrue("HTTP callback timed out", done.await(5, TimeUnit.SECONDS)); }
    }
    @Test public void queryUsesGetAndDifficultyAndParsesAShortEmptyResponse() throws Exception {
        CloudEndpoint endpoint = start(200, "{\"difficulty\":\"normal\",\"records\":[]}");
        Await<List<RankRecord>> result = new Await<>();
        client.list(endpoint, "normal", result); result.await();
        assertTrue(String.valueOf(result.error), result.success);
        assertTrue(result.value.isEmpty());
        RecordedRequest request = server.takeRequest(2, TimeUnit.SECONDS);
        assertNotNull(request);
        assertEquals("GET", request.getMethod());
        assertEquals("/api/ranks?difficulty=normal", request.getPath());
    }
    @Test public void uploadPostsOriginalRecordIdAndAcceptsCreated() throws Exception {
        CloudEndpoint endpoint = start(201, "{\"ok\":true,\"record_id\":\"same-id\"}");
        Await<Void> result = new Await<>(); client.upload(endpoint, record(), result); result.await();
        assertTrue(String.valueOf(result.error), result.success);
        RecordedRequest request = server.takeRequest(2, TimeUnit.SECONDS);
        assertNotNull(request); assertEquals("POST", request.getMethod());
        assertEquals("same-id", JsonParser.parseString(request.getBody().readUtf8())
                .getAsJsonObject().get("record_id").getAsString());
    }
    @Test public void uploadAcceptsIdempotentDuplicateAcknowledgement() throws Exception {
        CloudEndpoint endpoint = start(200, "{\"ok\":true,\"record_id\":\"same-id\"}");
        Await<Void> result = new Await<>(); client.upload(endpoint, record(), result); result.await();
        assertTrue(result.success);
    }
    @Test public void successfulHttpWithWrongRecordIdStillFails() throws Exception {
        CloudEndpoint endpoint = start(200, "{\"ok\":true,\"record_id\":\"other\"}");
        Await<Void> result = new Await<>(); client.upload(endpoint, record(), result); result.await();
        assertFalse(result.success); assertNotNull(result.error);
    }
    @Test public void serverFailureDoesNotBecomeAnEmptySuccessfulRanking() throws Exception {
        CloudEndpoint endpoint = start(500, "{\"message\":\"failed\"}");
        Await<List<RankRecord>> result = new Await<>(); client.list(endpoint, "normal", result); result.await();
        assertFalse(result.success); assertNull(result.value); assertNotNull(result.error);
    }
    @Test public void responseSizeLimitRejectsAnOversizedBody() throws Exception {
        CloudEndpoint endpoint = start(200, "x".repeat(1_048_578));
        Await<List<RankRecord>> result = new Await<>(); client.list(endpoint, "normal", result); result.await();
        assertFalse(result.success); assertNotNull(result.error);
    }
    @Test public void queryCanBeCancelledWhenPageOrDifficultyChanges() throws Exception {
        CloudEndpoint endpoint = start(new MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE));
        Await<List<RankRecord>> result = new Await<>();
        Call call = client.list(endpoint, "normal", result);
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS));
        call.cancel(); result.await();
        assertFalse(result.success); assertNotNull(result.error);
    }
}
