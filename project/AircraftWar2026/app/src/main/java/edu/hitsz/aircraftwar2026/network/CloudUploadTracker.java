package edu.hitsz.aircraftwar2026.network;

import java.util.HashMap;
import java.util.Map;

/** Per-endpoint upload states; a callback from an older attempt cannot replace a retry. */
// 职责：进程内上传状态表：以服务器源地址和记录 ID 为键，阻止重复上传；用尝试 token 忽略旧回调。不负责持久化上传队列。
public final class CloudUploadTracker {
    // 状态：IDLE 未上传、UPLOADING 上传中、UPLOADED 已确认成功、FAILED 失败可重试。
    public enum State { IDLE, UPLOADING, UPLOADED, FAILED }
    // 职责：单条上传尝试的 token 与状态，只有当前尝试回调才可更新。
    private static final class Entry {
        long token;
        State state;
    }
    private final Map<String, Entry> entries = new HashMap<>();
    private long nextToken;

    // 把源地址与记录 ID 合成状态键，更换服务器后不复用上个服务器的上传成功状态。
    public static String key(CloudEndpoint endpoint, String recordId) {
        return endpoint.origin + "\n" + recordId;
    }

    // 读取指定成绩的上传状态，没有记录时视为尚未上传。
    public State state(String key) {
        Entry entry = entries.get(key);
        return entry == null ? State.IDLE : entry.state;
    }

    // 若当前未上传中且未成功，分配新的尝试 token；返回 0 表示拒绝重复操作。
    public long begin(String key) {
        State current = state(key);
        if (current == State.UPLOADING || current == State.UPLOADED) return 0;
        Entry entry = new Entry();
        entry.token = ++nextToken;
        entry.state = State.UPLOADING;
        entries.put(key, entry);
        return entry.token;
    }

    // 仅匹配当前 token 且仍在上传时写入成功或失败，旧请求回调不能覆盖新尝试。
    public boolean complete(String key, long token, boolean success) {
        Entry entry = entries.get(key);
        if (entry == null || entry.token != token || entry.state != State.UPLOADING) return false;
        entry.state = success ? State.UPLOADED : State.FAILED;
        return true;
    }
}
