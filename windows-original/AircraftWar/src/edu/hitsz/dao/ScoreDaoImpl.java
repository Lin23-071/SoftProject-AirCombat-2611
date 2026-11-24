package edu.hitsz.dao;

import java.io.*;
import java.util.*;

/**
 * 得分数据访问对象实现类
 * @author 023
 */
public class ScoreDaoImpl implements ScoreDao {

    // 文件存储目录
    private static final String DATA_DIR = "scores/";

    public ScoreDaoImpl() {
        // 确保目录存在
        File dir = new File(DATA_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    @Override
    public void addScore(PlayerScore score, String difficulty) {
        List<PlayerScore> scores = getAllScores(difficulty);
        scores.add(score);
        // 按得分降序排序
        scores.sort((a, b) -> Integer.compare(b.getScore(), a.getScore()));
        // 只保留前10条
        if (scores.size() > 10) {
            scores = scores.subList(0, 10);
        }
        saveToFile(scores, getFilePath(difficulty));
    }

    @Override
    public List<PlayerScore> getAllScores(String difficulty) {
        return loadFromFile(getFilePath(difficulty));
    }

    @Override
    public void deleteScore(int index, String difficulty) {
        List<PlayerScore> scores = getAllScores(difficulty);
        if (index >= 0 && index < scores.size()) {
            scores.remove(index);
            saveToFile(scores, getFilePath(difficulty));
        }
    }

    /**
     * 获取对应难度的文件路径
     */
    private String getFilePath(String difficulty) {
        return DATA_DIR + "scores_" + difficulty + ".txt";
    }

    /**
     * 从文件加载得分记录
     */
    private List<PlayerScore> loadFromFile(String filePath) {
        List<PlayerScore> scores = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists()) {
            return scores;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length == 3) {
                    String playerName = parts[0];
                    int score = Integer.parseInt(parts[1]);
                    String date = parts[2];
                    scores.add(new PlayerScore(playerName, score, date));
                }
            }
        } catch (IOException e) {
            System.err.println("读取文件失败: " + e.getMessage());
        }
        return scores;
    }

    /**
     * 保存得分记录到文件
     */
    private void saveToFile(List<PlayerScore> scores, String filePath) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath))) {
            for (PlayerScore score : scores) {
                writer.write(score.getPlayerName() + ","
                        + score.getScore() + ","
                        + score.getDate());
                writer.newLine();
            }
        } catch (IOException e) {
            System.err.println("写入文件失败: " + e.getMessage());
        }
    }

}