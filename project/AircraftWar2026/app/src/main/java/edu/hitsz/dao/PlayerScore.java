package edu.hitsz.dao;

/**
 * 玩家得分记录（VO 数值对象）
 * @author 023
 */
public class PlayerScore implements Comparable<PlayerScore> {

    private String playerName;
    private int score;
    private String date;

    public PlayerScore(String playerName, int score, String date) {
        this.playerName = playerName;
        this.score = score;
        this.date = date;
    }

    public String getPlayerName() {
        return playerName;
    }

    public int getScore() {
        return score;
    }

    public String getDate() {
        return date;
    }

    @Override
    public String toString() {
        return String.format("%-10s %-8d %s", playerName, score, date);
    }

    @Override
    public int compareTo(PlayerScore other) {
        // 按得分降序排序（高分在前）
        return Integer.compare(other.score, this.score);
    }
}