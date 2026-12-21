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
// 职责：具体存储实现的选择点：create 当前返回 SQLite，createFileDao 提供文件版对照；切换时页面代码不变。
public final class ScoreDaoFactory {

    private static final String FILE_NAME = "scores.json";

    // 禁止实例化；存储实现通过静态工厂方法创建。
    private ScoreDaoFactory() {}

    // 返回正常运行使用的 SQLite 存储实现。
    public static ScoreDao create(Context applicationContext) {
        if (applicationContext == null) throw new IllegalArgumentException("applicationContext == null");
        return new SQLiteScoreDao(applicationContext);
    }

    /** 文件版仅用于 M4-1 阶段验证，正常运行时不走这里。 */
    // 在应用私有 files 目录创建文件版 DAO，仅用于阶段对照。
    public static ScoreDao createFileDao(Context applicationContext) {
        if (applicationContext == null) throw new IllegalArgumentException("applicationContext == null");
        File file = new File(applicationContext.getApplicationContext().getFilesDir(), FILE_NAME);
        return new FileScoreDao(file);
    }
}
