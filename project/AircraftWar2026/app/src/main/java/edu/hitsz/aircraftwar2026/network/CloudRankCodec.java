package edu.hitsz.aircraftwar2026.network;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import edu.hitsz.aircraftwar2026.ranking.RankRecord;

/** Explicit wire fields, with strict checks before data reaches the UI. */
// 职责：云榜协议与成绩对象的转换：显式映射下划线字段名，检查上传确认 ID、查询难度、数量、重复 ID 和数字类型。HTTP 成功但内容不合法仍算失败。
public final class CloudRankCodec {
    // 禁止实例化；云榜 JSON 协议通过静态编解码入口处理。
    private CloudRankCodec() { }

    // 把 RankRecord 显式映射为服务端约定的下划线 JSON 字段，保留原记录 ID。
    public static String encodeRecord(RankRecord record) {
        JsonObject json = new JsonObject();
        json.addProperty("record_id", record.getRecordId());
        json.addProperty("player_name", record.getPlayerName());
        json.addProperty("score", record.getScore());
        json.addProperty("difficulty", record.getDifficulty());
        json.addProperty("played_at", record.getPlayedAt());
        return json.toString();
    }

    // 只有 ok 为布尔 true 且 record_id 与本次上传一致才认可成功。
    public static void checkUploadReply(String body, String expectedId) {
        JsonObject json = object(JsonParser.parseString(body));
        JsonElement ok = json.get("ok");
        if (ok == null || !ok.isJsonPrimitive() || !ok.getAsJsonPrimitive().isBoolean()
                || !ok.getAsBoolean() || !expectedId.equals(text(json, "record_id"))) {
            throw new IllegalArgumentException("上传确认与本条成绩不匹配");
        }
    }

    // 校验难度、最多 20 条、记录字段与重复 ID；转换为 RankRecord 后按统一口径排序。
    public static List<RankRecord> decodeRanks(String body, String difficulty) {
        CloudEndpoint.requireDifficulty(difficulty);
        JsonObject json = object(JsonParser.parseString(body));
        if (!difficulty.equals(text(json, "difficulty"))) {
            throw new IllegalArgumentException("云榜难度不匹配");
        }
        JsonElement values = json.get("records");
        if (values == null || !values.isJsonArray()) throw new IllegalArgumentException("缺少榜单数组");
        JsonArray array = values.getAsJsonArray();
        if (array.size() > 20) throw new IllegalArgumentException("云榜超出约定的前20条");
        List<RankRecord> records = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonElement entry : array) {
            JsonObject item = object(entry);
            String id = text(item, "record_id");
            String mode = text(item, "difficulty");
            if (!difficulty.equals(mode) || !ids.add(id)) {
                throw new IllegalArgumentException("云榜含其他难度或重复记录");
            }
            long score = integer(item, "score");
            if (score > Integer.MAX_VALUE) throw new IllegalArgumentException("分数超出范围");
            records.add(new RankRecord(id, text(item, "player_name"), (int) score,
                    mode, integer(item, "played_at")));
        }
        records.sort(RankRecord.ORDER);
        return records;
    }

    // 要求 JSON 节点确实为对象，否则报告格式错误。
    private static JsonObject object(JsonElement element) {
        if (element == null || !element.isJsonObject()) throw new IllegalArgumentException("应为JSON对象");
        return element.getAsJsonObject();
    }

    // 要求字段确实为非空字符串，不依赖 Gson 的宽松类型转换。
    private static String text(JsonObject object, String field) {
        JsonElement value = object.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || value.getAsString().trim().isEmpty()) {
            throw new IllegalArgumentException("缺少字符串字段：" + field);
        }
        return value.getAsString();
    }

    // 校验 JSON 数字文本是非负整数并在 long 范围内，拒绝小数、字符串和溢出。
    private static long integer(JsonObject object, String field) {
        JsonElement value = object.get(field);
        if (value == null || !value.isJsonPrimitive()) throw new IllegalArgumentException("缺少数值字段");
        JsonPrimitive number = value.getAsJsonPrimitive();
        if (!number.isNumber() || !number.getAsString().matches("0|[1-9][0-9]*")) {
            throw new IllegalArgumentException("数值必须是非负整数：" + field);
        }
        try { return Long.parseLong(number.getAsString()); }
        catch (NumberFormatException error) { throw new IllegalArgumentException("数值超出范围", error); }
    }
}
