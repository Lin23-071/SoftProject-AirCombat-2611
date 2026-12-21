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
// 职责：本地 rank.db 的建库与升级入口：定义 scores 表、主键、列名和排序 SQL。数据库在应用私有目录，由 SQLiteOpenHelper 管理。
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

    // 以 Application Context 配置 rank.db 与版本号，具体建表交给 onCreate。
    public RankDbHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    // 数据库第一次创建时执行建表 SQL，不是每次打开页面都重建。
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_TABLE_SQL);
    }

    // 预留保留历史记录的升级迁移入口；当前版本尚不需要迁移操作。
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // 历史成绩必须保留：后续加字段在这里写 ALTER TABLE 迁移，不照搬课件的删表重建。
    }
}
