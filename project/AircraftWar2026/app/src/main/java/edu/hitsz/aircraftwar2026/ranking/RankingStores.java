package edu.hitsz.aircraftwar2026.ranking;

import android.content.Context;

/** 唯一数据接线点。Q 的存储就绪后在 Application 中注册适配工厂。 */
public final class RankingStores {
    public interface Factory { RankingStore create(Context applicationContext); }
    private static final Factory UNAVAILABLE = context -> {
        throw new IllegalStateException("Ranking storage has not been connected");
    };
    private static volatile Factory factory = UNAVAILABLE;
    private RankingStores() {}
    public static RankingStore open(Context context) {
        return factory.create(context.getApplicationContext());
    }
    public static void installFactory(Factory value) {
        if (value == null) throw new IllegalArgumentException("factory == null");
        factory = value;
    }
    public static void resetFactory() { factory = UNAVAILABLE; }
}
