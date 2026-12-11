package edu.hitsz.aircraftwar2026.ranking;

import android.os.Looper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** 仅 androidTest 使用，正式 APK 不包含内存存储或演示成绩。 */
public final class TestRankingStore implements RankingStore {
    public final Map<String, RankRecord> records = new LinkedHashMap<>();
    public final List<String> saveIds = new ArrayList<>();
    public volatile boolean failLoad, failSave, failDelete;
    public volatile CountDownLatch saveGate, loadGate;
    public final CountDownLatch saveEntered = new CountDownLatch(1);
    public final CountDownLatch loadEntered = new CountDownLatch(1);
    private void backgroundOnly() {
        if (Looper.myLooper() == Looper.getMainLooper()) throw new AssertionError("Storage on UI thread");
    }
    private void waitFor(CountDownLatch gate) {
        if (gate == null) return;
        try { if (!gate.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Test gate timeout"); }
        catch (InterruptedException e) { throw new IllegalStateException(e); }
    }
    @Override public List<RankRecord> getAllScores(String difficulty) {
        backgroundOnly();
        loadEntered.countDown();
        waitFor(loadGate);
        if (failLoad) throw new IllegalStateException("Test read failure");
        synchronized (records) {
            List<RankRecord> values = new ArrayList<>();
            for (RankRecord r : records.values()) if (difficulty.equals(r.getDifficulty())) values.add(r);
            return values;
        }
    }
    @Override public boolean addScore(RankRecord record) {
        backgroundOnly();
        synchronized (saveIds) { saveIds.add(record.getRecordId()); }
        saveEntered.countDown();
        waitFor(saveGate);
        if (failSave) return false;
        synchronized (records) { records.putIfAbsent(record.getRecordId(), record); }
        return true;
    }
    @Override public boolean deleteScore(String recordId) {
        backgroundOnly();
        if (failDelete) return false;
        synchronized (records) { return records.remove(recordId) != null; }
    }
    public int size() { synchronized (records) { return records.size(); } }
}
