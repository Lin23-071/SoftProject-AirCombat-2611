package edu.hitsz.basic;

/**
 * 游戏世界边界（替代 Windows 版 Main.WINDOW_WIDTH/HEIGHT 静态常量）。
 * 由 Android 端在 surfaceChanged 拿到真实屏幕尺寸后设置。
 */
public final class GameBounds {
    public static int WIDTH = 480;
    public static int HEIGHT = 800;

    private GameBounds() {}

    public static void set(int width, int height) {
        WIDTH = width;
        HEIGHT = height;
    }
}
