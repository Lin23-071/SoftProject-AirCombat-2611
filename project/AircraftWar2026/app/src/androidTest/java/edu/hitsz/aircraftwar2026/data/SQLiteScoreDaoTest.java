package edu.hitsz.aircraftwar2026.data;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import edu.hitsz.dao.PlayerScore;
import edu.hitsz.dao.ScoreDao;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.*;

/** M4-3：SQLite 存储的设备测试。运行前需连接模拟器或真机。 */
@RunWith(AndroidJUnit4.class)
public class SQLiteScoreDaoTest {

    private Context context;
    private ScoreDao dao;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        context.deleteDatabase(RankDbHelper.DB_NAME);
        dao = new SQLiteScoreDao(context);
    }

    @After
    public void tearDown() {
        context.deleteDatabase(RankDbHelper.DB_NAME);
    }

    @Test
    public void addScoresThenQueryByDifficultyInFixedOrder() {
        assertTrue(dao.addScore(new PlayerScore("id-1", "甲", 100, "easy", 100L)));
        assertTrue(dao.addScore(new PlayerScore("id-2", "乙", 300, "easy", 200L)));
        assertTrue(dao.addScore(new PlayerScore("id-3", "丙", 200, "hard", 300L)));

        List<PlayerScore> easy = dao.getAllScores("easy");
        assertEquals(2, easy.size());
        assertEquals("id-2", easy.get(0).getRecordId());
        assertEquals("id-1", easy.get(1).getRecordId());
        assertEquals(1, dao.getAllScores("hard").size());
        assertTrue(dao.getAllScores("normal").isEmpty());
    }

    @Test
    public void duplicateRecordIdIsNotInsertedTwice() {
        PlayerScore record = new PlayerScore("same-id", "甲", 100, "easy", 100L);
        assertTrue(dao.addScore(record));
        assertTrue(dao.addScore(record));
        assertEquals(1, dao.getAllScores("easy").size());
    }

    @Test
    public void deletesOnlySelectedRecordEvenWithSameNameScoreAndTime() {
        dao.addScore(new PlayerScore("id-1", "同名", 500, "hard", 1000L));
        dao.addScore(new PlayerScore("id-2", "同名", 500, "hard", 1000L));

        assertTrue(dao.deleteScore("id-1"));
        List<PlayerScore> left = dao.getAllScores("hard");
        assertEquals(1, left.size());
        assertEquals("id-2", left.get(0).getRecordId());
        assertFalse(dao.deleteScore("id-1"));
    }

    @Test
    public void recordsSurviveReopeningDao() {
        dao.addScore(new PlayerScore("id-1", "甲", 888, "normal", 123456L));

        ScoreDao reopened = new SQLiteScoreDao(context);
        List<PlayerScore> result = reopened.getAllScores("normal");
        assertEquals(1, result.size());
        assertEquals("甲", result.get(0).getPlayerName());
        assertEquals(888, result.get(0).getScore());
    }

    @Test
    public void specialCharactersAndSqlLikeInputAreStoredVerbatim() {
        String name = "林,巧 ' OR 1=1 -- \"Q\"\n换行";
        assertTrue(dao.addScore(new PlayerScore("id-1", name, 10, "easy", 1L)));
        assertEquals(name, dao.getAllScores("easy").get(0).getPlayerName());
    }
}
