package edu.hitsz.dao;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/** M4-0：成绩模型字段口径、构造校验与固定排序。 */
public class PlayerScoreTest {

    @Test public void reusesSameFieldsAsRankRecord() {
        PlayerScore record = new PlayerScore("id-1", "  林巧  ", 1200, "hard", 1733000000123L);
        assertEquals("id-1", record.getRecordId());
        assertEquals("林巧", record.getPlayerName());
        assertEquals(1200, record.getScore());
        assertEquals("hard", record.getDifficulty());
        assertEquals(1733000000123L, record.getPlayedAt());
        assertNotNull(record.getDate());
    }

    @Test public void rejectsInvalidRecordsAtDataLayerEntrance() {
        assertThrows(IllegalArgumentException.class,
                () -> new PlayerScore("", "林巧", 10, "easy", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> new PlayerScore("id", "  ", 10, "easy", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> new PlayerScore("id", "林巧", -1, "easy", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> new PlayerScore("id", "林巧", 10, "expert", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> new PlayerScore("id", "林巧", 10, "easy", -1L));
    }

    @Test public void convenienceConstructorGeneratesStableIdentityAndValidDifficulty() {
        PlayerScore record = new PlayerScore("Rin", 300, "normal");
        assertNotNull(record.getRecordId());
        assertFalse(record.getRecordId().isEmpty());
        assertTrue(record.getPlayedAt() > 0);
        assertEquals("normal", record.getDifficulty());
    }

    @Test public void ordersByScoreThenTimeThenRecordId() {
        PlayerScore low = new PlayerScore("id-a", "A", 100, "easy", 1000L);
        PlayerScore early = new PlayerScore("id-z", "B", 200, "easy", 100L);
        PlayerScore late = new PlayerScore("id-b", "C", 200, "easy", 200L);
        List<PlayerScore> list = new ArrayList<>();
        list.add(low);
        list.add(late);
        list.add(early);
        Collections.sort(list);
        assertEquals("id-z", list.get(0).getRecordId());
        assertEquals("id-b", list.get(1).getRecordId());
        assertEquals("id-a", list.get(2).getRecordId());
    }

    @Test public void sameNameAndScoreButDifferentIdsStaySeparate() {
        PlayerScore first = new PlayerScore("id-1", "同名", 500, "hard", 1000L);
        PlayerScore second = new PlayerScore("id-2", "同名", 500, "hard", 1000L);
        assertNotEquals(first.getRecordId(), second.getRecordId());
        assertEquals(first.getScore(), second.getScore());
        assertEquals(first.getPlayedAt(), second.getPlayedAt());
        // 排序位置由 recordId 决定，但两条记录仍然各自独立存在。
        assertTrue(first.compareTo(second) < 0);
    }
}
