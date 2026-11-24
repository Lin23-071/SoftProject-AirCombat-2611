package edu.hitsz.aircraftwar2026;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;

import java.util.HashMap;
import java.util.Map;

/**
 * 图片资源管理（Windows ImageManager 的 Android 完整版）。
 *
 * 对应关系：ImageIO.read(new FileInputStream("src/images/xxx.png"))
 *        → BitmapFactory.decodeResource(context.getResources(), R.drawable.xxx)
 *
 * 设计要点（对应课件第 8 节坑位）：
 *   - load() 只在 surfaceCreated 调一次，循环里只读缓存，不反复解码。
 *   - 背景图用 scaledBackground() 按屏幕尺寸生成一次缩放副本，不占原图。
 *   - 用 Application Context，不持有 Activity 引用，避免旋转屏幕内存泄漏。
 */
public final class ImageManager {

    public static Bitmap background;
    public static Bitmap hero;
    public static Bitmap heroBullet;
    public static Bitmap enemyBullet;
    public static Bitmap mobEnemy;
    public static Bitmap eliteEnemy;
    public static Bitmap elitePlusEnemy;
    public static Bitmap eliteProEnemy;
    public static Bitmap bossEnemy;
    public static Bitmap propBlood;
    public static Bitmap propBomb;
    public static Bitmap propBullet;
    public static Bitmap propBulletPlus;
    public static Bitmap propFreeze;

    private static final Map<String, Bitmap> CLASSNAME_IMAGE_MAP = new HashMap<>();
    private static boolean loaded = false;

    private ImageManager() {}

    /** 在 SurfaceView.surfaceCreated 里调用一次；重复调用安全（幂等）。 */
    public static void load(Context context) {
        if (loaded) return;
        Context app = context.getApplicationContext();

        background      = decode(app, R.drawable.bg);
        hero            = decode(app, R.drawable.hero);
        heroBullet      = decode(app, R.drawable.bullet_hero);
        enemyBullet     = decode(app, R.drawable.bullet_enemy);
        mobEnemy        = decode(app, R.drawable.mob);
        eliteEnemy      = decode(app, R.drawable.elite);
        elitePlusEnemy  = decode(app, R.drawable.elite_plus);
        eliteProEnemy   = decode(app, R.drawable.elite_pro);
        bossEnemy       = decode(app, R.drawable.boss);
        propBlood       = decode(app, R.drawable.prop_blood);
        propBomb        = decode(app, R.drawable.prop_bomb);
        propBullet      = decode(app, R.drawable.prop_bullet);
        propBulletPlus  = decode(app, R.drawable.prop_bullet_plus);
        propFreeze      = decode(app, R.drawable.prop_freeze);

        CLASSNAME_IMAGE_MAP.put("HeroAircraft", hero);
        CLASSNAME_IMAGE_MAP.put("MobEnemy", mobEnemy);
        CLASSNAME_IMAGE_MAP.put("HeroBullet", heroBullet);
        CLASSNAME_IMAGE_MAP.put("EnemyBullet", enemyBullet);
        CLASSNAME_IMAGE_MAP.put("EliteEnemy", eliteEnemy);
        CLASSNAME_IMAGE_MAP.put("ElitePlusEnemy", elitePlusEnemy);
        CLASSNAME_IMAGE_MAP.put("EliteProEnemy", eliteProEnemy);
        CLASSNAME_IMAGE_MAP.put("BossEnemy", bossEnemy);
        CLASSNAME_IMAGE_MAP.put("BloodProp", propBlood);
        CLASSNAME_IMAGE_MAP.put("BombProp", propBomb);
        CLASSNAME_IMAGE_MAP.put("FireProp", propBullet);
        CLASSNAME_IMAGE_MAP.put("SuperFireProp", propBulletPlus);
        CLASSNAME_IMAGE_MAP.put("FreezeProp", propFreeze);

        // 把图片真实尺寸注册给纯 Java 逻辑层，供碰撞判定使用
        edu.hitsz.basic.SpriteSize.put("HeroAircraft", hero.getWidth(), hero.getHeight());
        edu.hitsz.basic.SpriteSize.put("MobEnemy", mobEnemy.getWidth(), mobEnemy.getHeight());
        edu.hitsz.basic.SpriteSize.put("EliteEnemy", eliteEnemy.getWidth(), eliteEnemy.getHeight());
        edu.hitsz.basic.SpriteSize.put("ElitePlusEnemy", elitePlusEnemy.getWidth(), elitePlusEnemy.getHeight());
        edu.hitsz.basic.SpriteSize.put("EliteProEnemy", eliteProEnemy.getWidth(), eliteProEnemy.getHeight());
        edu.hitsz.basic.SpriteSize.put("BossEnemy", bossEnemy.getWidth(), bossEnemy.getHeight());
        edu.hitsz.basic.SpriteSize.put("HeroBullet", heroBullet.getWidth(), heroBullet.getHeight());
        edu.hitsz.basic.SpriteSize.put("EnemyBullet", enemyBullet.getWidth(), enemyBullet.getHeight());

        loaded = true;
    }

    /**
     * 生成铺满屏幕的背景副本（等比放大到覆盖，居中裁切由 draw 的 src/dst rect 完成）。
     * 在 surfaceChanged 拿到真实宽高后调用一次，不要放进 draw 循环。
     */
    public static Bitmap scaledBackground(int targetWidth, int targetHeight) {
        if (background == null || targetWidth <= 0 || targetHeight <= 0) return null;
        int w = background.getWidth();
        int h = background.getHeight();
        float scale = Math.max((float) targetWidth / w, (float) targetHeight / h);
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        return Bitmap.createBitmap(background, 0, 0, w, h, m, true);
    }

    private static Bitmap decode(Context context, int resId) {
        return BitmapFactory.decodeResource(context.getResources(), resId);
    }

    /** 对应原版 ImageManager.get(obj)：按类名取图；迁移逻辑层后也可直接取静态字段。 */
    public static Bitmap get(Object obj) {
        return obj == null ? null : CLASSNAME_IMAGE_MAP.get(obj.getClass().getSimpleName());
    }

    public static Bitmap get(String className) {
        return CLASSNAME_IMAGE_MAP.get(className);
    }
}
