package edu.hitsz.aircraftwar2026.data;

import edu.hitsz.dao.PlayerScore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 成绩列表与 JSON 文本的互转。纯 Java 实现，不依赖 org.json 或 Android SDK，
 * 因此可以在 JVM 单元测试里直接验证中文、逗号、引号和换行的往返。
 *
 * @author Q（林巧）
 */
// 职责：文件版成绩 JSON 编解码器：将 PlayerScore 列表写成文本并解析回来，处理字符串转义及格式错误；不负责文件路径或读写。
public final class ScoreJsonCodec {

    // 禁止实例化；文件 JSON 编解码只通过静态方法使用。
    private ScoreJsonCodec() {}

    // 把成绩列表编码为 JSON 文本，保留原记录 ID 和时间。
    public static String encode(List<PlayerScore> scores) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < scores.size(); i++) {
            if (i > 0) sb.append(',');
            PlayerScore s = scores.get(i);
            sb.append('{');
            appendString(sb, "record_id").append(':').append(quote(s.getRecordId()));
            sb.append(',');
            appendString(sb, "player_name").append(':').append(quote(s.getPlayerName()));
            sb.append(',');
            appendString(sb, "score").append(':').append(s.getScore());
            sb.append(',');
            appendString(sb, "difficulty").append(':').append(quote(s.getDifficulty()));
            sb.append(',');
            appendString(sb, "played_at").append(':').append(s.getPlayedAt());
            sb.append('}');
        }
        return sb.append(']').toString();
    }

    // 解析 JSON 数组并构造 PlayerScore；格式不合法时报告错误，不伪装成空列表。
    public static List<PlayerScore> decode(String json) {
        Object parsed = new Parser(json).parse();
        if (!(parsed instanceof List)) {
            throw new IllegalArgumentException("scores JSON must be an array");
        }
        List<PlayerScore> out = new ArrayList<>();
        for (Object item : (List<?>) parsed) {
            if (!(item instanceof Map)) {
                throw new IllegalArgumentException("score item must be an object");
            }
            Map<?, ?> obj = (Map<?, ?>) item;
            String recordId = string(obj, "record_id");
            String playerName = string(obj, "player_name");
            int score = number(obj, "score").intValue();
            String difficulty = string(obj, "difficulty");
            long playedAt = number(obj, "played_at").longValue();
            out.add(new PlayerScore(recordId, playerName, score, difficulty, playedAt));
        }
        return out;
    }

    // 读取或校验 JSON 字符串，处理转义字符及结束引号。
    private static String string(Map<?, ?> obj, String key) {
        Object v = obj.get(key);
        if (!(v instanceof String)) throw new IllegalArgumentException("missing string field: " + key);
        return (String) v;
    }

    // 读取或校验数值字段；外层还原成绩时再取 intValue 或 longValue。
    private static Number number(Map<?, ?> obj, String key) {
        Object v = obj.get(key);
        if (!(v instanceof Number)) throw new IllegalArgumentException("missing number field: " + key);
        return (Number) v;
    }

    // 给固定字段名加引号并追加到输出缓冲；玩家姓名等可变文本使用 quote 做转义。
    private static StringBuilder appendString(StringBuilder sb, String value) {
        return sb.append('"').append(value).append('"');
    }

    // 把原字符串编码成带引号及必要转义的 JSON 字符串。
    private static String quote(String value) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    /** 只处理本格式需要的 JSON 值类型，遇到非法结构直接抛错，不静默当成空数据。 */
    // 职责：轻量 JSON 读取器：保存当前文本和游标，按对象、数组、字符串与数字逐层解析。
    private static final class Parser {
        private final String src;
        private int pos;

        // 保存待解析文本，从游标 0 开始读取，不在构造时执行文件 I/O。
        Parser(String src) {
            if (src == null) throw new IllegalArgumentException("json == null");
            this.src = src;
        }

        // 解析根节点并要求后面没有多余内容，避免接受半段正确、后段损坏的 JSON。
        Object parse() {
            skipWs();
            Object value = value();
            skipWs();
            if (pos != src.length()) throw error("trailing content");
            return value;
        }

        // 按当前位置的字符选择解析对象、数组、文本、数字或关键字。
        private Object value() {
            skipWs();
            if (pos >= src.length()) throw error("unexpected end");
            char c = src.charAt(pos);
            switch (c) {
                case '{': return object();
                case '[': return array();
                case '"': return string();
                case 't': word("true"); return Boolean.TRUE;
                case 'f': word("false"); return Boolean.FALSE;
                case 'n': word("null"); return null;
                default: return number();
            }
        }

        // 读取大括号中的键值对，逐项验证冒号、逗号和结束符。
        private Map<String, Object> object() {
            Map<String, Object> map = new LinkedHashMap<>();
            expect('{');
            skipWs();
            if (consume('}')) return map;
            while (true) {
                skipWs();
                String key = string();
                skipWs();
                expect(':');
                map.put(key, value());
                skipWs();
                if (consume(',')) continue;
                if (consume('}')) return map;
                throw error("expected ',' or '}'");
            }
        }

        // 逐项读取 JSON 数组并验证分隔符与结束符。
        private List<Object> array() {
            List<Object> list = new ArrayList<>();
            expect('[');
            skipWs();
            if (consume(']')) return list;
            while (true) {
                list.add(value());
                skipWs();
                if (consume(',')) continue;
                if (consume(']')) return list;
                throw error("expected ',' or ']'");
            }
        }

        // 读取或校验 JSON 字符串，处理转义字符及结束引号。
        private String string() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c != '\\') { sb.append(c); continue; }
                if (pos >= src.length()) throw error("bad escape");
                char e = src.charAt(pos++);
                switch (e) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (pos + 4 > src.length()) throw error("bad unicode escape");
                        sb.append((char) Integer.parseInt(src.substring(pos, pos + 4), 16));
                        pos += 4;
                        break;
                    default: throw error("bad escape character");
                }
            }
            throw error("unterminated string");
        }

        // 读取可带小数或指数的 JSON 数字；无法转换的文本带游标位置报错。
        private Number number() {
            int start = pos;
            consume('-');
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
            boolean floating = false;
            if (pos < src.length() && src.charAt(pos) == '.') {
                floating = true;
                pos++;
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
            }
            if (pos < src.length() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
                floating = true;
                pos++;
                consume('+');
                consume('-');
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) pos++;
            }
            String token = src.substring(start, pos);
            if (token.isEmpty() || "-".equals(token)) throw error("bad number");
            try {
                return floating ? Double.valueOf(token) : Long.valueOf(token);
            } catch (NumberFormatException e) {
                throw error("bad number: " + token);
            }
        }

        // 匹配 JSON 固定关键字，避免接受不完整的值。
        private void word(String expected) {
            if (!src.startsWith(expected, pos)) throw error("expected " + expected);
            pos += expected.length();
        }

        // 跳过 JSON 中允许的空白，将游标移到下一个有效字符。
        private void skipWs() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
        }

        // 若当前位置匹配目标字符则消费并返回 true。
        private boolean consume(char c) {
            if (pos < src.length() && src.charAt(pos) == c) { pos++; return true; }
            return false;
        }

        // 要求当前位置为指定字符，否则带位置报告语法错误。
        private void expect(char c) {
            if (!consume(c)) throw error("expected '" + c + "'");
        }

        // 创建含当前读取位置的解析异常，帮助定位损坏的文件内容。
        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException("Invalid scores JSON at " + pos + ": " + message);
        }
    }
}
