package edu.hitsz.ui;

import edu.hitsz.dao.PlayerScore;
import edu.hitsz.dao.ScoreDao;
import edu.hitsz.dao.ScoreDaoImpl;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

public class RankingDialog extends JFrame {

    private ScoreDao scoreDao;
    private String currentDifficulty;
    private JTable scoreTable;
    private DefaultTableModel tableModel;

    public RankingDialog(String difficulty) {
        this.currentDifficulty = difficulty;
        this.scoreDao = new ScoreDaoImpl();

        setTitle("排行榜 - " + getDifficultyName(difficulty));
        setSize(500, 400);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        initUI();
        loadData();
    }

    private void initUI() {
        setLayout(new BorderLayout());

        // 表格列名
        String[] columnNames = {"名次", "玩家名", "得分", "时间"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // 表格不可编辑
            }
        };
        scoreTable = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(scoreTable);
        add(scrollPane, BorderLayout.CENTER);

        // 底部按钮面板
        JPanel buttonPanel = new JPanel();
        JButton deleteButton = new JButton("删除选中记录");
        JButton refreshButton = new JButton("刷新");
        JButton backButton = new JButton("返回");

        deleteButton.addActionListener(e -> deleteSelectedRow());
        refreshButton.addActionListener(e -> loadData());
        backButton.addActionListener(e -> dispose());

        buttonPanel.add(deleteButton);
        buttonPanel.add(refreshButton);
        buttonPanel.add(backButton);
        add(buttonPanel, BorderLayout.SOUTH);
    }

    private void loadData() {
        // 清空表格
        tableModel.setRowCount(0);

        // 从 DAO 获取数据
        List<PlayerScore> scores = scoreDao.getAllScores(currentDifficulty);

        // 添加到表格
        for (int i = 0; i < scores.size(); i++) {
            PlayerScore ps = scores.get(i);
            Object[] row = {
                    i + 1,                    // 名次
                    ps.getPlayerName(),       // 玩家名
                    ps.getScore(),            // 得分
                    ps.getDate()              // 时间
            };
            tableModel.addRow(row);
        }
    }

    private void deleteSelectedRow() {
        int selectedRow = scoreTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "请先选中要删除的记录");
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                "确定要删除这条记录吗？",
                "确认删除",
                JOptionPane.YES_NO_OPTION);

        if (confirm == JOptionPane.YES_OPTION) {
            // 注意：这里删除的是按排序后的位置，需要对应到实际数据
            List<PlayerScore> scores = scoreDao.getAllScores(currentDifficulty);
            scoreDao.deleteScore(selectedRow, currentDifficulty);
            loadData(); // 刷新表格
            JOptionPane.showMessageDialog(this, "删除成功");
        }
    }

    private String getDifficultyName(String difficulty) {
        switch (difficulty) {
            case "easy": return "简单模式";
            case "hard": return "困难模式";
            default: return "普通模式";
        }
    }
}