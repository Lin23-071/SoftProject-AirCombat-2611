package edu.hitsz.ui;

import javax.swing.*;
import java.awt.*;

public class DifficultyMenu {

    private JPanel mainPanel;
    private JLabel titleLabel;
    private JButton easyButton;
    private JButton normalButton;
    private JButton hardButton;
    private JButton rankButton;

    public DifficultyMenu() {
        mainPanel = new JPanel(new GridLayout(5, 1, 10, 50));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(50, 50, 50, 50));

        titleLabel = new JLabel("飞机大战 - 选择难度", SwingConstants.CENTER);
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 28));

        easyButton = new JButton("简单模式");
        normalButton = new JButton("普通模式");
        hardButton = new JButton("困难模式");
        rankButton = new JButton("查看排行榜");

        Font btnFont = new Font("微软雅黑", Font.PLAIN, 20);
        easyButton.setFont(btnFont);
        normalButton.setFont(btnFont);
        hardButton.setFont(btnFont);
        rankButton.setFont(btnFont);

        mainPanel.add(titleLabel);
        mainPanel.add(easyButton);
        mainPanel.add(normalButton);
        mainPanel.add(hardButton);
        mainPanel.add(rankButton);
    }

    public JPanel getMainPanel() {
        return mainPanel;
    }

    // 🆕 添加 getter 方法
    public JButton getEasyButton() {
        return easyButton;
    }

    public JButton getNormalButton() {
        return normalButton;
    }

    public JButton getHardButton() {
        return hardButton;
    }

    public JButton getRankButton() {
        return rankButton;
    }
}