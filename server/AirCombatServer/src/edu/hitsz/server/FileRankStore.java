package edu.hitsz.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Zero-dependency fallback: JSON file with atomic replacement, same interface as SQLite. */
public final class FileRankStore implements RankStore {
    private final Path file;

    public FileRankStore(Path file) {
        this.file = file;
        try {
            Files.createDirectories(file.getParent());
        } catch (IOException error) {
            throw new IllegalStateException("无法创建数据目录：" + error.getMessage(), error);
        }
    }

    private Map<String, RankRecord> read() {
        Map<String, RankRecord> records = new LinkedHashMap<>();
        if (!Files.exists(file)) {
            return records;
        }
        try {
            String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            if (text.trim().isEmpty()) {
                return records;
            }
            Object parsed = Json.parse(text);
            if (!(parsed instanceof List)) {
                throw new IllegalStateException("成绩文件不是数组，拒绝伪装成空榜");
            }
            for (Object item : (List<?>) parsed) {
                RankRecord record = RankRecord.fromMap(Json.object(item));
                records.put(record.recordId, record);
            }
        } catch (IOException | IllegalArgumentException error) {
            throw new IllegalStateException("成绩文件读取失败：" + error.getMessage(), error);
        }
        return records;
    }

    private void write(Map<String, RankRecord> records) {
        List<Object> items = new ArrayList<>();
        for (RankRecord record : records.values()) {
            items.add(record.toMap());
        }
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.write(temp, Json.write(items).getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException error) {
            throw new IllegalStateException("成绩文件写入失败：" + error.getMessage(), error);
        }
    }

    @Override
    public synchronized boolean insert(RankRecord record) {
        Map<String, RankRecord> records = read();
        if (records.containsKey(record.recordId)) {
            return false;
        }
        records.put(record.recordId, record);
        write(records);
        return true;
    }

    @Override
    public synchronized List<RankRecord> list(String difficulty, int limit) {
        List<RankRecord> result = new ArrayList<>();
        for (RankRecord record : read().values()) {
            if (record.difficulty.equals(difficulty)) {
                result.add(record);
            }
        }
        result.sort(null);
        return result.size() > limit ? new ArrayList<>(result.subList(0, limit)) : result;
    }

    @Override
    public String description() {
        return "JSONFile(" + file + ")";
    }
}
