package edu.hitsz.aircraftwar2026.data;

import edu.hitsz.dao.PlayerScore;
import edu.hitsz.dao.ScoreDao;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 文件版成绩存储：应用私有目录下的 JSON 文件。路径只来自 Context.getFilesDir()，
 * 不写死磁盘路径，也不需要公共存储权限。
 *
 * @author Q（林巧）
 */
public class FileScoreDao implements ScoreDao {

    private final File file;

    public FileScoreDao(File file) {
        if (file == null) throw new IllegalArgumentException("file == null");
        this.file = file;
    }

    @Override
    public synchronized boolean addScore(PlayerScore record) {
        if (record == null) return false;
        List<PlayerScore> all = readAll();
        for (PlayerScore existing : all) {
            if (existing.getRecordId().equals(record.getRecordId())) {
                return true; // 同一局重试不新增第二条
            }
        }
        all.add(record);
        writeAll(all);
        return true;
    }

    @Override
    public synchronized List<PlayerScore> getAllScores(String difficulty) {
        List<PlayerScore> result = new ArrayList<>();
        for (PlayerScore record : readAll()) {
            if (record.getDifficulty().equals(difficulty)) result.add(record);
        }
        Collections.sort(result); // 复用 PlayerScore.compareTo 的固定排序口径
        return result;
    }

    @Override
    public synchronized boolean deleteScore(String recordId) {
        List<PlayerScore> all = readAll();
        boolean removed = all.removeIf(record -> record.getRecordId().equals(recordId));
        if (removed) writeAll(all);
        return removed;
    }

    private List<PlayerScore> readAll() {
        if (!file.exists()) return new ArrayList<>();
        try {
            String json = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            if (json.trim().isEmpty()) return new ArrayList<>();
            return ScoreJsonCodec.decode(json);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read scores file: " + file.getPath(), e);
        }
    }

    private void writeAll(List<PlayerScore> records) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IOException("cannot create directory: " + parent.getPath());
            }
            Files.write(file.toPath(), ScoreJsonCodec.encode(records).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("cannot write scores file: " + file.getPath(), e);
        }
    }
}
