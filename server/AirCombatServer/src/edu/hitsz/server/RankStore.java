package edu.hitsz.server;

import java.util.List;

/** Server-owned persistence; the Android client never touches these files. */
public interface RankStore extends AutoCloseable {
    /** @return true when a new row was added, false when the same record_id already existed. */
    boolean insert(RankRecord record);

    /** Sorted by score DESC, played_at ASC, record_id ASC; at most limit rows. */
    List<RankRecord> list(String difficulty, int limit);

    String description();

    @Override
    default void close() {
    }
}
