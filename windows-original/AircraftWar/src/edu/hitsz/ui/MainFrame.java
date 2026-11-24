package edu.hitsz.ui;

import edu.hitsz.application.BaseGame;
import edu.hitsz.application.EasyGame;
import edu.hitsz.application.NormalGame;
import edu.hitsz.application.HardGame;
import edu.hitsz.application.Main;

import javax.swing.*;
import java.awt.*;

public class MainFrame extends JFrame {

    private CardLayout cardLayout;
    private JPanel cardPanel;

    private DifficultyMenu difficultyMenu;
    private BaseGame gamePanel;
    private JPanel gameContainer;

    public MainFrame() {
        setTitle("飞机大战");
        setSize(Main.WINDOW_WIDTH, Main.WINDOW_HEIGHT);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);

        difficultyMenu = new DifficultyMenu();
        cardPanel.add(difficultyMenu.getMainPanel(), "menu");

        difficultyMenu.getEasyButton().addActionListener(e -> startGame("easy"));
        difficultyMenu.getNormalButton().addActionListener(e -> startGame("normal"));
        difficultyMenu.getHardButton().addActionListener(e -> startGame("hard"));
        difficultyMenu.getRankButton().addActionListener(e -> showRanking());

        gameContainer = new JPanel();
        gameContainer.setLayout(new BorderLayout());
        cardPanel.add(gameContainer, "game");

        add(cardPanel);
        setVisible(true);
    }

    private void startGame(String difficulty) {
        gameContainer.removeAll();

        switch (difficulty) {
            case "easy":
                gamePanel = new EasyGame(difficulty);
                break;
            case "hard":
                gamePanel = new HardGame(difficulty);
                break;
            default:
                gamePanel = new NormalGame(difficulty);
                break;
        }

        gameContainer.add(gamePanel, BorderLayout.CENTER);
        gameContainer.revalidate();
        gameContainer.repaint();

        cardLayout.show(cardPanel, "game");
        gamePanel.action();
    }

    private void showRanking() {
        String difficulty = JOptionPane.showInputDialog(this,
                "请输入要查看的难度（easy/normal/hard）:",
                "normal");
        if (difficulty != null && !difficulty.trim().isEmpty()) {
            new RankingDialog(difficulty).setVisible(true);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MainFrame());
    }
}