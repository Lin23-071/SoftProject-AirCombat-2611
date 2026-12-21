package edu.hitsz.aircraftwar2026.ranking;

import android.content.Context;

/** 唯一数据接线点。Q 的存储就绪后在 Application 中注册适配工厂。 */
// 职责：页面获取存储实现的统一入口：Application 注册工厂；open 使用应用 Context 创建适配器，页面不绑定具体数据库类。
public final class RankingStores {
    // 职责：存储工厂契约：使用应用 Context 构建页面需要的 RankingStore。
    public interface Factory { RankingStore create(Context applicationContext); }
    private static final Factory UNAVAILABLE = context -> {
        throw new IllegalStateException("Ranking storage has not been connected");
    };
    private static volatile Factory factory = UNAVAILABLE;
    // 禁止实例化；存储工厂的注册和获取使用静态入口。
    private RankingStores() {}
    // 通过已注册工厂返回页面存储端口，使用 applicationContext 避免持有 Activity。
    public static RankingStore open(Context context) {
        return factory.create(context.getApplicationContext());
    }
    // 安装实际存储工厂，由 Application 在启动时完成接线。
    public static void installFactory(Factory value) {
        if (value == null) throw new IllegalArgumentException("factory == null");
        factory = value;
    }
    // 恢复未接线状态，主要供隔离验证或重新配置使用。
    public static void resetFactory() { factory = UNAVAILABLE; }
}
