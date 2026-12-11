package edu.hitsz.aircraftwar2026.data;

import edu.hitsz.dao.PlayerScore;
import edu.hitsz.dao.ScoreDao;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.*;

/** M4-1：文件存储的增删查、排序口径、持久化与错误处理。 */
public class FileScoreDaoTest {

    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private ScoreDao dao() {
        return new FileScoreDao(new File(folder.getRoot(), "scores.json"));
    }

    @Test public void addScoresThenQueryByDifficultyInFixedOrder() {
        ScoreDao dao = dao();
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

    @Test public void duplicateRecordIdIsNotInsertedTwice() {
        ScoreDao dao = dao();
        PlayerScore record = new PlayerScore("same-id", "甲", 100, "easy", 100L);
        assertTrue(dao.addScore(record));
        assertTrue(dao.addScore(record));
        assertEquals(1, dao.getAllScores("easy").size());
    }

    @Test public void deletesOnlySelectedRecordEvenWithSameNameScoreAndTime() {
        ScoreDao dao = dao();
        dao.addScore(new PlayerScore("id-1", "同名", 500, "hard", 1000L));
        dao.addScore(new PlayerScore("id-2", "同名", 500, "hard", 1000L));

        assertTrue(dao.deleteScore("id-1"));
        List<PlayerScore> left = dao.getAllScores("hard");
        assertEquals(1, left.size());
        assertEquals("id-2", left.get(0).getRecordId());
        assertFalse(dao.deleteScore("id-1"));
    }

    @Test public void recordsSurviveReopeningDao() {
        File file = new File(folder.getRoot(), "scores.json");
        new FileScoreDao(file).addScore(new PlayerScore("id-1", "甲", 888, "normal", 123456L));
        assertTrue(file.exists());

        List<PlayerScore> reopened = new FileScoreDao(file).getAllScores("normal");
        assertEquals(1, reopened.size());
        assertEquals("甲", reopened.get(0).getPlayerName());
        assertEquals(888, reopened.get(0).getScore());

        assertTrue(new FileScoreDao(file).deleteScore("id-1"));
        assertTrue(new FileScoreDao(file).getAllScores("normal").isEmpty());
    }

    @Test public void specialCharactersRoundTripThroughJson() {
        String name = "林,巧 \"Q\"\n换行\t制表\\斜杠";
        ScoreDao dao = dao();
        assertTrue(dao.addScore(new PlayerScore("id-1", name, 10, "easy", 1L)));
        assertEquals(name, dao.getAllScores("easy").get(0).getPlayerName());
    }

    @Test public void corruptedFileDoesNotPretendToBeAnEmptyBoard() {
        File file = new File(folder.getRoot(), "scores.json");
        try {
            Files.write(file.toPath(), "{not json".getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        try {
            new FileScoreDao(file).getAllScores("easy");
            fail("读取失败必须反馈错误，不能伪装成空榜");
        } catch (RuntimeException expected) {
            assertNotNull(expected.getMessage());
        }
    }
}
