package edu.hitsz.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** B2 primary storage: server-side SQLite, matching the course PDF p.7 / p.18 ("写入 SQLite / MySQL"). */
public final class SqliteRankStore implements RankStore {
    private final String url;

    public SqliteRankStore(String dbPath) {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException("缺少 sqlite-jdbc 驱动，请用 -cp 带上驱动 jar 或改用 --store file", error);
        }
        Path database = Paths.get(dbPath);
        if (database.getParent() != null) {
            try {
                Files.createDirectories(database.getParent());
            } catch (IOException error) {
                throw new IllegalStateException("无法创建服务端数据目录：" + error.getMessage(), error);
            }
        }
        this.url = "jdbc:sqlite:" + dbPath;
        try (Connection connection = DriverManager.getConnection(url);
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS scores ("
                    + "record_id TEXT PRIMARY KEY, player_name TEXT NOT NULL, "
                    + "score INTEGER NOT NULL, difficulty TEXT NOT NULL, played_at INTEGER NOT NULL)");
        } catch (SQLException error) {
            throw new IllegalStateException("SQLite 建表失败：" + error.getMessage(), error);
        }
    }

    @Override
    public synchronized boolean insert(RankRecord record) {
        String sql = "INSERT OR IGNORE INTO scores(record_id, player_name, score, difficulty, played_at)"
                + " VALUES(?, ?, ?, ?, ?)";
        try (Connection connection = DriverManager.getConnection(url);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, record.recordId);
            statement.setString(2, record.playerName);
            statement.setInt(3, record.score);
            statement.setString(4, record.difficulty);
            statement.setLong(5, record.playedAt);
            return statement.executeUpdate() == 1;
        } catch (SQLException error) {
            throw new IllegalStateException("成绩入库失败：" + error.getMessage(), error);
        }
    }

    @Override
    public synchronized List<RankRecord> list(String difficulty, int limit) {
        String sql = "SELECT record_id, player_name, score, difficulty, played_at FROM scores"
                + " WHERE difficulty = ? ORDER BY score DESC, played_at ASC, record_id ASC LIMIT ?";
        List<RankRecord> result = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(url);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, difficulty);
            statement.setInt(2, limit);
            try (ResultSet cursor = statement.executeQuery()) {
                while (cursor.next()) {
                    result.add(new RankRecord(cursor.getString(1), cursor.getString(2),
                            cursor.getInt(3), cursor.getString(4), cursor.getLong(5)));
                }
            }
        } catch (SQLException error) {
            throw new IllegalStateException("榜单查询失败：" + error.getMessage(), error);
        }
        return result;
    }

    @Override
    public String description() {
        return "SQLite(" + url + ")";
    }
}
