package edu.hitsz.aircraftwar2026.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * 排行榜数据库：rank.db / scores 表 / 初始版本 1。
 * 用 Application Context 创建；升级只做保留数据的迁移，不删表重建。
 *
 * @author Q（林巧）
 */
public class RankDbHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "rank.db";
    public static final int DB_VERSION = 1;
    public static final String TABLE_SCORES = "scores";

    public static final String COL_RECORD_ID = "record_id";
    public static final String COL_PLAYER_NAME = "player_name";
    public static final String COL_SCORE = "score";
    public static final String COL_DIFFICULTY = "difficulty";
    public static final String COL_PLAYED_AT = "played_at";

    static final String CREATE_TABLE_SQL = "CREATE TABLE " + TABLE_SCORES + " ("
            + COL_RECORD_ID + " TEXT PRIMARY KEY, "
            + COL_PLAYER_NAME + " TEXT NOT NULL, "
            + COL_SCORE + " INTEGER NOT NULL, "
            + COL_DIFFICULTY + " TEXT NOT NULL, "
            + COL_PLAYED_AT + " INTEGER NOT NULL" + ")";

    static final String ORDER_BY = COL_SCORE + " DESC, " + COL_PLAYED_AT + " ASC, " + COL_RECORD_ID + " ASC";

    public RankDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_TABLE_SQL);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // 历史成绩必须保留：后续加字段在这里写 ALTER TABLE 迁移，不照搬课件的删表重建。
    }
}
