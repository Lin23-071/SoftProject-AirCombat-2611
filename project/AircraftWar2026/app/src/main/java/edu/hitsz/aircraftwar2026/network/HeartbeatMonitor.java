package edu.hitsz.aircraftwar2026.network;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Main-thread-owned heartbeat bookkeeping. Times must use a monotonic clock. */
public final class HeartbeatMonitor {
    public static final long INTERVAL_MILLIS = 5_000;
    public static final long TIMEOUT_MILLIS = 15_000;
    private final Map<String, Long> pending = new LinkedHashMap<>();
    private boolean active;
    private long lastPingAt;
    private long lastPongAt;

    public void start(long now) {
        stop();
        active = true;
        lastPingAt = now;
        lastPongAt = now;
    }

    public void stop() {
        active = false;
        pending.clear();
    }

    public boolean shouldPing(long now) {
        return active && !isTimedOut(now) && now - lastPingAt >= INTERVAL_MILLIS;
    }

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

    public boolean recordPong(String requestId, long now) {
        if (!active || isTimedOut(now)) return false;
        prune(now);
        if (pending.remove(requestId) == null) return false;
        lastPongAt = now;
        return true;
    }

    public boolean isTimedOut(long now) {
        return active && now - lastPongAt >= TIMEOUT_MILLIS;
    }

    private void prune(long now) {
        Iterator<Long> sentTimes = pending.values().iterator();
        while (sentTimes.hasNext()) {
            if (now - sentTimes.next() >= TIMEOUT_MILLIS) sentTimes.remove();
        }
    }
}
