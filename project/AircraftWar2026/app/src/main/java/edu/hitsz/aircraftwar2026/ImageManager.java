package edu.hitsz.aircraftwar2026;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.util.HashMap;
import java.util.Map;

/**
 * 图片资源管理（Windows ImageManager 的 Android 版骨架）。
 *
 * 对应课件第 2 步「资源与图片加载」：把 ImageIO.read(new FileInputStream(...))
 * 换成 BitmapFactory.decodeResource(getResources(), R.drawable.xxx)。
 *
 * 待卷完成的改造（写在 AI 使用日志「我改了什么」）：
 *   1. 在 surfaceCreated 里调一次 ImageManager.load(context)，不要在 draw() 里反复解码。
 *   2. 大图（bg 约 400KB）可按屏幕尺寸缩放，见 04-实验2-知识梳理第 8 节「图片反复加载」坑。
 *   3. 用 get() 替换原版 ImageManager.get(obj)，或保留静态字段由逻辑层直接取。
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

    private ImageManager() {}

    /** 在 SurfaceView.surfaceCreated 里调用一次，之后 draw() 只读缓存。 */
    public static void load(Context context) {
        background      = decode(context, R.drawable.bg);
        hero            = decode(context, R.drawable.hero);
        heroBullet      = decode(context, R.drawable.bullet_hero);
        enemyBullet     = decode(context, R.drawable.bullet_enemy);
        mobEnemy        = decode(context, R.drawable.mob);
        eliteEnemy      = decode(context, R.drawable.elite);
        elitePlusEnemy  = decode(context, R.drawable.elite_plus);
        eliteProEnemy   = decode(context, R.drawable.elite_pro);
        bossEnemy       = decode(context, R.drawable.boss);
        propBlood       = decode(context, R.drawable.prop_blood);
        propBomb        = decode(context, R.drawable.prop_bomb);
        propBullet      = decode(context, R.drawable.prop_bullet);
        propBulletPlus  = decode(context, R.drawable.prop_bullet_plus);
        propFreeze      = decode(context, R.drawable.prop_freeze);

        // 原版用类名做索引；迁移逻辑层后按实际包名补全映射。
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
    }

    private static Bitmap decode(Context context, int resId) {
        return BitmapFactory.decodeResource(context.getResources(), resId);
    }

    public static Bitmap get(String className) {
        return CLASSNAME_IMAGE_MAP.get(className);
    }
}
