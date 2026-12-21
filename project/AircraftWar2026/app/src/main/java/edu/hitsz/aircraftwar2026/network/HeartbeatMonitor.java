package edu.hitsz.aircraftwar2026.network;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Main-thread-owned heartbeat bookkeeping. Times must use a monotonic clock. */
// 职责：纯 Java 心跳状态：调用方传入单调时间，决定何时发 PING、验证对应 PONG 及何时超时。发送成功入队或普通消息到达不代表心跳确认。
public final class HeartbeatMonitor {
    public static final long INTERVAL_MILLIS = 5_000;
    public static final long TIMEOUT_MILLIS = 15_000;
    private final Map<String, Long> pending = new LinkedHashMap<>();
    private boolean active;
    private long lastPingAt;
    private long lastPongAt;

    // 重置上一轮状态，以建连时刻作为首个心跳确认基准。
    public void start(long now) {
        stop();
        active = true;
        lastPingAt = now;
        lastPongAt = now;
    }

    // 停止监控并清除未确认请求，旧连接 PONG 不得影响下一轮。
    public void stop() {
        active = false;
        pending.clear();
    }

    // 只有监控有效、尚未超时并且距上次发送达到间隔才返回 true。
    public boolean shouldPing(long now) {
        return active && !isTimedOut(now) && now - lastPingAt >= INTERVAL_MILLIS;
    }

    // 登记实际已入发送队列的自动 PING 编号和时间，清理过期请求并限制待确认数量。
    public boolean recordPing(String requestId, long now) {
        if (requestId == null || requestId.trim().isEmpty()
                || !shouldPing(now) || pending.containsKey(requestId)) {
            return false;
        }
        prune(now);
        if (pending.size() >= 3) {
            Iterator<String> ids = pending.keySet().iterator();
            ids.next();
            ids.remove();
        }
        pending.put(requestId, now);
        lastPingAt = now;
        return true;
    }

    // 只有匹配尚未过期的待确认编号才续期；重复、未知或已经超时的 PONG 均无效。
    public boolean recordPong(String requestId, long now) {
        if (!active || isTimedOut(now)) return false;
        prune(now);
        if (pending.remove(requestId) == null) return false;
        lastPongAt = now;
        return true;
    }

    // 从最后一次有效 PONG 或建连时刻计算无确认时长，不以普通消息或发送动作续期。
    public boolean isTimedOut(long now) {
        return active && now - lastPongAt >= TIMEOUT_MILLIS;
    }

    // 删除超过心跳有效期的编号，避免很晚到达的旧响应恢复连接存活状态。
    private void prune(long now) {
        Iterator<Long> sentTimes = pending.values().iterator();
        while (sentTimes.hasNext()) {
            if (now - sentTimes.next() >= TIMEOUT_MILLIS) sentTimes.remove();
        }
    }
}
