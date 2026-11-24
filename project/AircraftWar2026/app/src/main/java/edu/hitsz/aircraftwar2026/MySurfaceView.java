package edu.hitsz.aircraftwar2026;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import androidx.annotation.NonNull;

import edu.hitsz.aircraft.AbstractAircraft;
import edu.hitsz.application.GameCore;
import edu.hitsz.basic.AbstractFlyingObject;
import edu.hitsz.basic.GameBounds;
import edu.hitsz.bullet.BaseBullet;

/**
 * 游戏画布：SurfaceView + 独立绘制线程。
 * 四步迁移第 4 步——GameCore 驱动逻辑，这里只负责「画」和「收触屏」。
 */
public class MySurfaceView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    private volatile boolean running = false;
    private Thread drawThread;
    private final SurfaceHolder holder;
    private int screenWidth = 480, screenHeight = 800;
    private Bitmap scaledBackground;
    private GameCore game;

    public MySurfaceView(android.content.Context context) {
        super(context);
        holder = getHolder();
        holder.addCallback(this);
        setFocusable(true);
    }

    /** 手指位置由 MainActivity.onTouchEvent 调用，更新英雄机中心坐标。 */
    public void moveHeroTo(float x, float y) {
        if (game != null) game.heroAircraft.setLocation(x, y);
    }

    private void draw() {
        Canvas canvas = holder.lockCanvas();
        if (canvas == null) return;
        try {
            if (scaledBackground != null) {
                int sw = scaledBackground.getWidth();
                int sh = scaledBackground.getHeight();
                int left = Math.max(0, (sw - screenWidth) / 2);
                int top = Math.max(0, (sh - screenHeight) / 2);
                canvas.drawBitmap(scaledBackground,
                        new Rect(left, top, left + screenWidth, top + screenHeight),
                        new Rect(0, 0, screenWidth, screenHeight), null);
            }
            if (game != null) {
                drawObjects(canvas, game.enemyBullets);
                drawObjects(canvas, game.heroBullets);
                drawObjects(canvas, game.props);
                drawObjects(canvas, game.enemyAircrafts);
                drawCentered(canvas, ImageManager.hero,
                        game.heroAircraft.getLocationX(), game.heroAircraft.getLocationY());
            }
        } finally {
            holder.unlockCanvasAndPost(canvas);
        }
    }

    private void drawObjects(Canvas canvas, Iterable<? extends AbstractFlyingObject> objects) {
        for (AbstractFlyingObject o : objects) {
            if (o.notValid()) continue;
            Bitmap bmp = ImageManager.get(o);
            if (bmp != null) drawCentered(canvas, bmp, o.getLocationX(), o.getLocationY());
        }
    }

    private void drawCentered(Canvas canvas, Bitmap bmp, int x, int y) {
        if (bmp != null) {
            canvas.drawBitmap(bmp, x - bmp.getWidth() / 2f, y - bmp.getHeight() / 2f, null);
        }
    }

    @Override
    public void run() {
        while (running) {
            synchronized (holder) {
                if (game != null && !game.gameOver) game.step();
                draw();
            }
            try {
                Thread.sleep(40);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder h) {
        ImageManager.load(getContext().getApplicationContext());
        GameBounds.set(screenWidth, screenHeight);
        game = new GameCore("normal");
        running = true;
        drawThread = new Thread(this);
        drawThread.start();
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder h, int format, int width, int height) {
        screenWidth = width;
        screenHeight = height;
        GameBounds.set(width, height);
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
