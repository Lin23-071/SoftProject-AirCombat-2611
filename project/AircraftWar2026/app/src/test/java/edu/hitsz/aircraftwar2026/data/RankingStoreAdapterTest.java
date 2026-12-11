package edu.hitsz.aircraftwar2026.data;

import edu.hitsz.aircraftwar2026.ranking.RankRecord;
import edu.hitsz.aircraftwar2026.ranking.RankingStore;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.List;

import static org.junit.Assert.*;

/** M4-4 联调：UI 数据端口与成绩 DAO 之间的适配转换。 */
public class RankingStoreAdapterTest {

    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private RankingStore store() {
        return new RankingStoreAdapter(new FileScoreDao(new File(folder.getRoot(), "scores.json")));
    }

    @Test public void savedRankRecordIsReadBackWithAllFiveFields() {
        RankingStore store = store();
        assertTrue(store.addScore(new RankRecord("id-1", "  林,巧  ", 1200, "hard", 1733000000123L)));

        List<RankRecord> result = store.getAllScores("hard");
        assertEquals(1, result.size());
        RankRecord record = result.get(0);
        assertEquals("id-1", record.getRecordId());
        assertEquals("林,巧", record.getPlayerName());
        assertEquals(1200, record.getScore());
        assertEquals("hard", record.getDifficulty());
        assertEquals(1733000000123L, record.getPlayedAt());
    }

    @Test public void queryUsesPageOrderAndFiltersDifficulty() {
        RankingStore store = store();
        store.addScore(new RankRecord("id-b", "乙", 900, "normal", 10L));
        store.addScore(new RankRecord("id-a", "甲", 900, "normal", 10L));
        store.addScore(new RankRecord("id-c", "丙", 1000, "easy", 5L));

        List<RankRecord> normal = store.getAllScores("normal");
        assertEquals(2, normal.size());
        assertEquals("id-a", normal.get(0).getRecordId());
        assertEquals("id-b", normal.get(1).getRecordId());
        assertEquals(1000, store.getAllScores("easy").get(0).getScore());
        assertTrue(store.getAllScores("hard").isEmpty());
    }

    @Test public void duplicateRecordIdAndDeleteByIdWorkThroughAdapter() {
        RankingStore store = store();
        RankRecord record = new RankRecord("id-1", "同名", 500, "hard", 1000L);
        assertTrue(store.addScore(record));
        assertTrue(store.addScore(record));
        store.addScore(new RankRecord("id-2", "同名", 500, "hard", 1000L));

        assertTrue(store.deleteScore("id-1"));
        List<RankRecord> left = store.getAllScores("hard");
        assertEquals(1, left.size());
        assertEquals("id-2", left.get(0).getRecordId());
        assertFalse(store.deleteScore("id-1"));
    }
}
