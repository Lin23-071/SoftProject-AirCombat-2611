package edu.hitsz.aircraftwar2026;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import edu.hitsz.basic.SpriteSize;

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
 *   - 用 Application Context，不持有 Activity 引用，避免旋转屏幕内存泄漏。
 */
// 职责：Android 图片资源入口：从 res/drawable 解码并缓存 Bitmap，登记 SpriteSize，使绘制图片与游戏碰撞尺寸一致。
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

    // 禁止实例化；图片缓存由静态 load 和 get 管理。
    private ImageManager() {}

    /** 在 SurfaceView.surfaceCreated 里调用一次；重复调用安全（幂等）。 */
    // 从 drawable 加载并缓存各类图片，把真实图片尺寸登记到 SpriteSize 供逻辑碰撞使用。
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

        for (Map.Entry<String, Bitmap> entry : CLASSNAME_IMAGE_MAP.entrySet()) {
            Bitmap bitmap = entry.getValue();
            SpriteSize.put(entry.getKey(), bitmap.getWidth(), bitmap.getHeight());
        }
        loaded = true;
    }

    // 使用 BitmapFactory 解码并关闭按屏幕密度自动缩放，保持贴图尺寸与碰撞尺寸一致。
    private static Bitmap decode(Context context, int resId) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        Bitmap bitmap = BitmapFactory.decodeResource(context.getResources(), resId, options);
        bitmap.setDensity(Bitmap.DENSITY_NONE);
        return bitmap;
    }

    /** 对应原版 ImageManager.get(obj)：按类名取图；迁移逻辑层后也可直接取静态字段。 */
    // 按资源对应关系获取已缓存的 Bitmap，绘制时不重复解码图片。
    public static Bitmap get(Object obj) {
        return obj == null ? null : CLASSNAME_IMAGE_MAP.get(obj.getClass().getSimpleName());
    }

    // 按资源对应关系获取已缓存的 Bitmap，绘制时不重复解码图片。
    public static Bitmap get(String className) {
        return CLASSNAME_IMAGE_MAP.get(className);
    }
}
