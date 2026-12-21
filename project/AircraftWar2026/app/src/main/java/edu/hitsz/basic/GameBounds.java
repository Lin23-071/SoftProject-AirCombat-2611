package edu.hitsz.basic;

/**
 * 游戏世界边界（替代 Windows 版 Main.WINDOW_WIDTH/HEIGHT 静态常量）。
 * 由 Android 端在 surfaceChanged 拿到真实屏幕尺寸后设置。
 */
// 职责：游戏逻辑坐标系的宽高；屏幕适配层更新边界，游戏对象据此生成、移动和判断出界。这里不是手机像素尺寸。
public final class GameBounds {
    public static int WIDTH = 480;
    public static int HEIGHT = 800;

    // 禁止实例化；场地边界统一通过本类的静态成员访问。
    private GameBounds() {}

    // 由适配层更新逻辑场地宽高，生成和边界判断统一读取这里。
    public static void set(int width, int height) {
        WIDTH = width;
        HEIGHT = height;
    }
}
