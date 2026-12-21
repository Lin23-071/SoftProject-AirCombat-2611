package edu.hitsz.basic;

import java.util.HashMap;
import java.util.Map;

/**
 * 精灵尺寸注册表（纯 Java，不依赖 Android / Swing）。
 *
 * 原版由 BufferedImage.getWidth() 隐式提供碰撞尺寸；Android 端图片是 Bitmap，
 * 两者类型不同。这里改成「按类名注册宽高」：
 *   - 平台层（ImageManager.load 之后）把 14 张图的真实尺寸 put 进来；
 *   - 逻辑层 AbstractFlyingObject 构造时按 getClass().getSimpleName() 查表。
 * 这样逻辑层完全不碰 android.graphics，碰撞算法可以与原版逐字对照。
 */
// 职责：保存图片对应的碰撞尺寸，让纯 Java 游戏对象获得宽高而不用依赖 Android Bitmap。由 ImageManager 加载图片后登记。
public final class SpriteSize {
    private static final Map<String, int[]> SIZES = new HashMap<>();

    // 禁止实例化；图片尺寸登记表通过静态方法共享。
    private SpriteSize() {}

    // 按飞行物类型登记图片尺寸。
    public static void put(String className, int width, int height) {
        SIZES.put(className, new int[]{width, height});
    }

    // 按类型查询已登记尺寸，供飞行物初始化碰撞大小。
    public static int[] get(String className) {
        return SIZES.get(className);
    }
}
