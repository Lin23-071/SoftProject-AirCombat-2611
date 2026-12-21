package edu.hitsz.aircraftwar2026.network;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;
import java.util.List;
import edu.hitsz.aircraftwar2026.ranking.RankRecord;
import static org.junit.Assert.*;

public class CloudRankCodecTest {
    private RankRecord record(String id, int score, long time) {
        return new RankRecord(id, "卷\"\\\n玩家", score, "normal", time);
    }
    private String list(RankRecord... records) {
        JsonObject json = new JsonObject();
        json.addProperty("difficulty", "normal");
        JsonArray values = new JsonArray();
        for (RankRecord record : records) values.add(JsonParser.parseString(CloudRankCodec.encodeRecord(record)));
        json.add("records", values);
        return json.toString();
    }
    @Test public void uploadUsesWireNamesAndPreservesIdentityAndEscapedName() {
        RankRecord record = record("original-id", 42, 1234);
        String body = CloudRankCodec.encodeRecord(record);
        JsonObject json = JsonParser.parseString(body).getAsJsonObject();
        assertEquals("original-id", json.get("record_id").getAsString());
        assertEquals(record.getPlayerName(), json.get("player_name").getAsString());
        assertEquals(1234, json.get("played_at").getAsLong());
        assertFalse(json.has("recordId"));
        assertEquals(body, CloudRankCodec.encodeRecord(record));
    }
    @Test public void successfulEmptyRankingIsNotAnError() {
        assertTrue(CloudRankCodec.decodeRanks(list(), "normal").isEmpty());
    }
    @Test public void scoresHaveStableScoreTimeAndIdOrdering() {
        List<RankRecord> records = CloudRankCodec.decodeRanks(list(
                record("z", 10, 1), record("b", 20, 2), record("a", 20, 2), record("c", 20, 1)), "normal");
        assertEquals("c", records.get(0).getRecordId());
        assertEquals("a", records.get(1).getRecordId());
        assertEquals("b", records.get(2).getRecordId());
        assertEquals("z", records.get(3).getRecordId());
    }
    @Test public void rootOrRecordDifficultyMismatchIsRejected() {
        invalid(() -> CloudRankCodec.decodeRanks(list(record("x", 1, 0)), "hard"));
        JsonObject root = JsonParser.parseString(list(record("x", 1, 0))).getAsJsonObject();
        root.getAsJsonArray("records").get(0).getAsJsonObject().addProperty("difficulty", "hard");
        invalid(() -> CloudRankCodec.decodeRanks(root.toString(), "normal"));
    }
    @Test public void duplicateRecordsAreRejected() {
        invalid(() -> CloudRankCodec.decodeRanks(list(record("x", 1, 0), record("x", 2, 0)), "normal"));
    }
    @Test public void malformedOrMissingRecordFieldsAreRejected() {
        invalid(() -> CloudRankCodec.decodeRanks("not json", "normal"));
        invalid(() -> CloudRankCodec.decodeRanks("{\"difficulty\":\"normal\"}", "normal"));
        invalid(() -> CloudRankCodec.decodeRanks("{\"difficulty\":\"normal\",\"records\":[{}]}", "normal"));
    }
    @Test public void scoreStringsDecimalsNegativesAndOverflowAreRejected() {
        for (String number : new String[]{"\"1\"", "1.5", "-1", "2147483648"}) {
            String body = list(record("x", 1, 0)).replace("\"score\":1", "\"score\":" + number);
            invalid(() -> CloudRankCodec.decodeRanks(body, "normal"));
        }
    }
    @Test public void timestampMustBeAnInRangeNonnegativeInteger() {
        for (String number : new String[]{"\"1\"", "1.5", "-1", "9223372036854775808"}) {
            String body = list(record("x", 1, 0)).replace("\"played_at\":0", "\"played_at\":" + number);
            invalid(() -> CloudRankCodec.decodeRanks(body, "normal"));
        }
    }
    @Test public void cloudLimitDoesNotSilentlyDropAdditionalRecords() {
        RankRecord[] records = new RankRecord[21];
        for (int i = 0; i < records.length; i++) records[i] = record("r" + i, i, i);
        invalid(() -> CloudRankCodec.decodeRanks(list(records), "normal"));
    }
    @Test public void uploadAcknowledgementRequiresTrueAndMatchingRecordId() {
        CloudRankCodec.checkUploadReply("{\"ok\":true,\"record_id\":\"x\"}", "x");
        for (String reply : new String[]{"{\"ok\":false,\"record_id\":\"x\"}",
                "{\"ok\":true,\"record_id\":\"other\"}", "{\"ok\":\"true\",\"record_id\":\"x\"}", "{}"}) {
            invalid(() -> CloudRankCodec.checkUploadReply(reply, "x"));
        }
    }
    private void invalid(Runnable action) {
        try { action.run(); fail("Expected invalid cloud data"); }
        catch (RuntimeException expected) { }
    }
}
