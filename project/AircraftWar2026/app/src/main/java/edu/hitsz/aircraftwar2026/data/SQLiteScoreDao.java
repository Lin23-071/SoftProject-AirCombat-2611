package edu.hitsz.aircraftwar2026.data;

import android.content.Context;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import edu.hitsz.dao.PlayerScore;
import edu.hitsz.dao.ScoreDao;

import java.util.ArrayList;
import java.util.List;

/**
 * SQLite 版成绩存储。与 FileScoreDao 遵守同一个 ScoreDao 接口，
 * 切换实现时只改 ScoreDaoFactory，展示层不用改。
 *
 * @author Q（林巧）
 */
public class SQLiteScoreDao implements ScoreDao {

    private final RankDbHelper helper;

    public SQLiteScoreDao(Context context) {
        if (context == null) throw new IllegalArgumentException("context == null");
        this.helper = new RankDbHelper(context);
    }

    @Override
    public boolean addScore(PlayerScore record) {
        if (record == null) return false;
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(RankDbHelper.COL_RECORD_ID, record.getRecordId());
        values.put(RankDbHelper.COL_PLAYER_NAME, record.getPlayerName());
        values.put(RankDbHelper.COL_SCORE, record.getScore());
        values.put(RankDbHelper.COL_DIFFICULTY, record.getDifficulty());
        values.put(RankDbHelper.COL_PLAYED_AT, record.getPlayedAt());
        // 同一 recordId 重试：主键冲突视为已保存，不新增第二条。
        long rowId = db.insertWithOnConflict(RankDbHelper.TABLE_SCORES, null, values,
                SQLiteDatabase.CONFLICT_IGNORE);
        return rowId != -1 || exists(record.getRecordId());
    }

    @Override
    public List<PlayerScore> getAllScores(String difficulty) {
        SQLiteDatabase db = helper.getReadableDatabase();
        List<PlayerScore> result = new ArrayList<>();
        String[] columns = {
                RankDbHelper.COL_RECORD_ID, RankDbHelper.COL_PLAYER_NAME,
                RankDbHelper.COL_SCORE, RankDbHelper.COL_DIFFICULTY, RankDbHelper.COL_PLAYED_AT
        };
        // Cursor 用完必须关闭；查询失败抛异常，不伪装成空榜。
        try (Cursor cursor = db.query(RankDbHelper.TABLE_SCORES, columns,
                RankDbHelper.COL_DIFFICULTY + "=?", new String[]{difficulty},
                null, null, RankDbHelper.ORDER_BY)) {
            while (cursor.moveToNext()) {
                result.add(new PlayerScore(
                        cursor.getString(cursor.getColumnIndexOrThrow(RankDbHelper.COL_RECORD_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(RankDbHelper.COL_PLAYER_NAME)),
                        cursor.getInt(cursor.getColumnIndexOrThrow(RankDbHelper.COL_SCORE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(RankDbHelper.COL_DIFFICULTY)),
                        cursor.getLong(cursor.getColumnIndexOrThrow(RankDbHelper.COL_PLAYED_AT))
                ));
            }
        }
        return result;
    }

    @Override
    public boolean deleteScore(String recordId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        // 参数化条件，不把用户输入或姓名拼进 SQL；按 ID 删除，不按名次/位置。
        return db.delete(RankDbHelper.TABLE_SCORES,
                RankDbHelper.COL_RECORD_ID + "=?", new String[]{recordId}) > 0;
    }

    private boolean exists(String recordId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor cursor = db.query(RankDbHelper.TABLE_SCORES,
                new String[]{RankDbHelper.COL_RECORD_ID},
                RankDbHelper.COL_RECORD_ID + "=?", new String[]{recordId},
                null, null, null)) {
            return cursor.moveToFirst();
        }
    }
}
