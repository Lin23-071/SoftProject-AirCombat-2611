package edu.hitsz.aircraftwar2026.data;

import android.content.Context;

import edu.hitsz.dao.ScoreDao;

import java.io.File;

/**
 * 存储实现的唯一切换点。M4-4 起返回 SQLite 版；文件版保留用于阶段验证与对照。
 * UI 与调用方不直接 new 具体存储类。
 *
 * @author Q（林巧）
 */
public final class ScoreDaoFactory {

    private static final String FILE_NAME = "scores.json";

    private ScoreDaoFactory() {}

    public static ScoreDao create(Context applicationContext) {
        if (applicationContext == null) throw new IllegalArgumentException("applicationContext == null");
        return new SQLiteScoreDao(applicationContext);
    }

    /** 文件版仅用于 M4-1 阶段验证，正常运行时不走这里。 */
    public static ScoreDao createFileDao(Context applicationContext) {
        if (applicationContext == null) throw new IllegalArgumentException("applicationContext == null");
        File file = new File(applicationContext.getApplicationContext().getFilesDir(), FILE_NAME);
        return new FileScoreDao(file);
    }
}
