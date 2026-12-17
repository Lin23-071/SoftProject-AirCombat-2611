package edu.hitsz.aircraftwar2026.network;

import java.util.HashMap;
import java.util.Map;

/** Per-endpoint upload states; a callback from an older attempt cannot replace a retry. */
public final class CloudUploadTracker {
    public enum State { IDLE, UPLOADING, UPLOADED, FAILED }
    private static final class Entry {
        long token;
        State state;
    }
    private final Map<String, Entry> entries = new HashMap<>();
    private long nextToken;

    public static String key(CloudEndpoint endpoint, String recordId) {
        return endpoint.origin + "\n" + recordId;
    }

    public State state(String key) {
        Entry entry = entries.get(key);
        return entry == null ? State.IDLE : entry.state;
    }

    public long begin(String key) {
        State current = state(key);
        if (current == State.UPLOADING || current == State.UPLOADED) return 0;
        Entry entry = new Entry();
        entry.token = ++nextToken;
        entry.state = State.UPLOADING;
        entries.put(key, entry);
        return entry.token;
    }

    public boolean complete(String key, long token, boolean success) {
        Entry entry = entries.get(key);
        if (entry == null || entry.token != token || entry.state != State.UPLOADING) return false;
        entry.state = success ? State.UPLOADED : State.FAILED;
        return true;
    }
}
