package edu.hitsz.aircraftwar2026;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import androidx.annotation.NonNull;

/**
 * 游戏画布（SurfaceView + 独立绘制线程）。
 * 当前进度：课件四步迁移第 2 步——资源与图片加载。
 * 画真实背景与英雄机；手指位置由 MainActivity.onTouchEvent 写入 x/y。
 */
public class MySurfaceView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    public float x = 200, y = 600;

    private volatile boolean running = false;
    private Thread drawThread;
    private final SurfaceHolder holder;
    private int screenWidth = 480, screenHeight = 800;
    private Bitmap scaledBackground;

    public MySurfaceView(android.content.Context context) {
        super(context);
        holder = getHolder();
        holder.addCallback(this);
        setFocusable(true);
    }

    private void draw() {
        Canvas canvas = holder.lockCanvas();
        if (canvas == null) return;
        try {
            // 背景：等比放大后居中裁切铺满
            if (scaledBackground != null) {
                int sw = scaledBackground.getWidth();
                int sh = scaledBackground.getHeight();
                int left = Math.max(0, (sw - screenWidth) / 2);
                int top = Math.max(0, (sh - screenHeight) / 2);
                Rect src = new Rect(left, top, left + screenWidth, top + screenHeight);
                Rect dst = new Rect(0, 0, screenWidth, screenHeight);
                canvas.drawBitmap(scaledBackground, src, dst, null);
            }
            // 英雄机：以手指位置为中心
            Bitmap hero = ImageManager.hero;
            if (hero != null) {
                canvas.drawBitmap(hero, x - hero.getWidth() / 2f, y - hero.getHeight() / 2f, null);
            }
        } finally {
            holder.unlockCanvasAndPost(canvas);
        }
    }

    @Override
    public void run() {
        while (running) {
            synchronized (holder) {
                draw();
            }
            try {
                Thread.sleep(16);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder h) {
        ImageManager.load(getContext().getApplicationContext());
        running = true;
        drawThread = new Thread(this);
        drawThread.start();
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder h, int format, int width, int height) {
        screenWidth = width;
        screenHeight = height;
        scaledBackground = ImageManager.scaledBackground(width, height);
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder h) {
        running = false;
        if (drawThread != null) {
            try {
                drawThread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            drawThread = null;
        }
    }
}
