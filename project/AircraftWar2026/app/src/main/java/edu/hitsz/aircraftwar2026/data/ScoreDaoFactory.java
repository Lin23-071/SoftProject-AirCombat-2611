package edu.hitsz.aircraftwar2026.data;

import android.content.Context;

import edu.hitsz.dao.ScoreDao;

import java.io.File;

/**
 * 存储实现的唯一切换点。M4-1 返回文件版；M4-3 的 SQLite 实现就绪后只改这里，
 * UI 与调用方不直接 new 具体存储类。
 *
 * @author Q（林巧）
 */
public final class ScoreDaoFactory {

    private static final String FILE_NAME = "scores.json";

    private ScoreDaoFactory() {}

    public static ScoreDao create(Context applicationContext) {
        if (applicationContext == null) throw new IllegalArgumentException("applicationContext == null");
        File file = new File(applicationContext.getApplicationContext().getFilesDir(), FILE_NAME);
        return new FileScoreDao(file);
    }
}
