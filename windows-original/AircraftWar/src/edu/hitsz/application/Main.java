package edu.hitsz.application;

import edu.hitsz.ui.MainFrame;
import javax.swing.*;
import java.awt.*;

/**
 * 程序入口
 * @author hitsz
 */
public class Main {

    public static final int WINDOW_WIDTH = 512;
    public static final int WINDOW_HEIGHT = 768;

    public static void main(String[] args) {

        System.out.println("Hello Aircraft War");

        // 直接启动难度选择界面
        SwingUtilities.invokeLater(() -> new MainFrame());
    }
}