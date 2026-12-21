package edu.hitsz.server;

import java.nio.file.Path;

/** Picks server-owned persistence: SQLite per the course requirement, file store as no-driver fallback. */
public final class RankStoreFactory {
    private RankStoreFactory() {
    }

    public static RankStore create(Path dataDir, String preference) {
        Path sqlite = dataDir.resolve("cloud-ranks.db");
        Path json = dataDir.resolve("cloud-ranks.json");
        if ("file".equals(preference)) {
            return new FileRankStore(json);
        }
        if ("sqlite".equals(preference)) {
            return new SqliteRankStore(sqlite.toString());
        }
        try {
            return new SqliteRankStore(sqlite.toString());
        } catch (IllegalStateException missingDriver) {
            System.out.println("[store] 未检测到 sqlite-jdbc 驱动，降级为零依赖 JSON 文件存储；"
                    + "课件要求的服务端数据库路径请用 --store sqlite 并带上驱动 jar");
            return new FileRankStore(json);
        }
    }
}
