package edu.hitsz.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** B2: JDK HttpServer route, POST /api/ranks and GET /api/ranks?difficulty=... */
public final class CloudRankHandler implements HttpHandler {
    public static final int TOP_N = 20;
    private static final int MAX_BODY = 1_048_576;
    private final RankStore store;

    public CloudRankHandler(RankStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            switch (exchange.getRequestMethod()) {
                case "POST":
                    upload(exchange);
                    break;
                case "GET":
                    list(exchange);
                    break;
                default:
                    reply(exchange, 405, errorBody("METHOD_NOT_ALLOWED", "仅支持 POST / GET"));
            }
        } catch (IllegalArgumentException error) {
            reply(exchange, 400, errorBody("BAD_REQUEST", error.getMessage()));
        } catch (IllegalStateException error) {
            reply(exchange, 500, errorBody("INTERNAL", error.getMessage()));
        } catch (IOException error) {
            throw error;
        } catch (RuntimeException error) {
            reply(exchange, 500, errorBody("INTERNAL", "服务端异常"));
        } finally {
            exchange.close();
        }
    }

    private void upload(HttpExchange exchange) throws IOException {
        byte[] body = readBody(exchange.getRequestBody());
        RankRecord record = RankRecord.fromMap(Json.object(Json.parse(
                new String(body, StandardCharsets.UTF_8))));
        boolean added = store.insert(record);
        Map<String, Object> response = Json.map();
        response.put("ok", Boolean.TRUE);
        response.put("record_id", record.recordId);
        reply(exchange, added ? 201 : 200, Json.write(response));
    }

    private void list(HttpExchange exchange) throws IOException {
        String difficulty = queryParameter(exchange.getRequestURI().getRawQuery(), "difficulty");
        if (difficulty == null || !RankRecord.isDifficulty(difficulty)) {
            throw new IllegalArgumentException("difficulty 必填，且只能是 easy / normal / hard");
        }
        List<Object> records = new ArrayList<>();
        for (RankRecord record : store.list(difficulty, TOP_N)) {
            records.add(record.toMap());
        }
        Map<String, Object> response = Json.map();
        response.put("difficulty", difficulty);
        response.put("records", records);
        reply(exchange, 200, Json.write(response));
    }

    private static byte[] readBody(InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(MAX_BODY + 1);
        if (bytes.length > MAX_BODY) {
            throw new IllegalArgumentException("请求体过大");
        }
        return bytes;
    }

    private static String queryParameter(String rawQuery, String key) {
        if (rawQuery == null) {
            return null;
        }
        for (String pair : rawQuery.split("&")) {
            int separator = pair.indexOf('=');
            if (separator < 0) {
                continue;
            }
            String name = URLDecoder.decode(pair.substring(0, separator), StandardCharsets.UTF_8);
            if (key.equals(name)) {
                return URLDecoder.decode(pair.substring(separator + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static String errorBody(String code, String message) {
        Map<String, Object> body = Json.map();
        body.put("code", code);
        body.put("message", message == null ? "" : message);
        return Json.write(body);
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
