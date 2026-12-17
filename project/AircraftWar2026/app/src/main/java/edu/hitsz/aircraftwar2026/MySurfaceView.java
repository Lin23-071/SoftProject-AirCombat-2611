package edu.hitsz.aircraftwar2026;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Log;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import androidx.annotation.NonNull;
import java.util.concurrent.TimeUnit;

import edu.hitsz.application.GameCore;
import edu.hitsz.basic.AbstractFlyingObject;
import edu.hitsz.basic.GameBounds;
import edu.hitsz.aircraftwar2026.music.AudioSink;

/** 在同一游戏坐标系中更新对象、绘制战场和处理触摸。 */
public class MySurfaceView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
    private static final long FRAME_NANOS = TimeUnit.MILLISECONDS.toNanos(GameCore.STEP_MILLIS);
    private static final String FRAME_TAG = "AircraftWarFrames";
    private final Object stateLock = new Object();
    // UI 线程只发布最近的触点，游戏线程在下一次逻辑更新前读取。
    private final Object touchLock = new Object();
    private float touchX, touchY;
    private boolean touchPending;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect backgroundCrop = new Rect();
    private final Rect field = new Rect();
    private volatile boolean running;
    private Thread drawThread;
    private GameCore game;
    private AudioSink audioSink;
    private OnGameOverListener gameOverListener;
    private OnGameStateListener gameStateListener;
    private int publishedScore = Integer.MIN_VALUE;
    private boolean publishedGameOver;
    private boolean gameOverNotified;
    private boolean paused = true;
    private String difficulty;
    private float scale;
    private int scroll;

    public interface OnGameOverListener {
        void onGameOver(int score);
    }

    /** Called on the game thread with values only, never mutable game collections. */
    public interface OnGameStateListener {
        void onGameState(int score, boolean gameOver);
    }

    public void setOnGameStateListener(OnGameStateListener listener) {
        synchronized (stateLock) {
            gameStateListener = listener;
            publishedScore = Integer.MIN_VALUE;
            publishedGameOver = false;
        }
    }

    public void setOnGameOverListener(OnGameOverListener listener) {
        synchronized (stateLock) {
            gameOverListener = listener;
        }
    }

    public void setPaused(boolean paused) {
        synchronized (stateLock) {
            this.paused = paused;
            synchronized (touchLock) {
                touchPending = false;
            }
        }
    }

    public MySurfaceView(Context context) {
        this(context, "normal");
    }

    public MySurfaceView(Context context, String difficulty) {
        super(context);
        this.difficulty = difficulty;
        initialize();
    }

    public MySurfaceView(Context context, AttributeSet attributes) {
        super(context, attributes);
        this.difficulty = "normal";
        initialize();
    }

    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    public void setAudioSink(AudioSink audioSink) {
        synchronized (stateLock) {
            this.audioSink = audioSink;
            if (game != null) game.setAudioSink(audioSink);
        }
    }

    private void initialize() {
        getHolder().addCallback(this);
        paint.setColor(Color.WHITE);
        paint.setTextSize(20);
        paint.setShadowLayer(2, 1, 1, Color.BLACK);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            synchronized (touchLock) {
                touchX = event.getX();
                touchY = event.getY();
                touchPending = true;
            }
        }
        return true;
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder holder) {
        ImageManager.load(getContext());
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) {
        if (width <= 0 || height <= 0) return;
        synchronized (stateLock) {
            // 保留 PC 版 512 × 768 的素材和速度比例，较长的一边扩展可玩区域。
            scale = Math.min(width / 512f, height / 768f);
            field.set(0, 0, Math.round(width / scale), Math.round(height / scale));
            GameBounds.set(field.width(), field.height());
            Bitmap bg = ImageManager.background;
            float cover = Math.max(field.width() / (float) bg.getWidth(),
                    field.height() / (float) bg.getHeight());
            int cropWidth = Math.round(field.width() / cover);
            int cropHeight = Math.round(field.height() / cover);
            int left = (bg.getWidth() - cropWidth) / 2;
            int top = (bg.getHeight() - cropHeight) / 2;
            backgroundCrop.set(left, top, left + cropWidth, top + cropHeight);
            scroll %= field.height();
            if (game == null) {
                game = new GameCore(difficulty);
                game.setAudioSink(audioSink);
            }
            game.moveHeroTo(game.heroAircraft.getLocationX(), game.heroAircraft.getLocationY());
        }
        if (drawThread == null) {
            running = true;
            drawThread = new Thread(this, "AircraftWar-loop");
            drawThread.start();
        }
    }

    @Override
    public void run() {
        SurfaceHolder holder = getHolder();
        boolean traceHits = Log.isLoggable(FRAME_TAG, Log.DEBUG);
        long lastHitStart = 0;
        while (running) {
            long start = System.nanoTime();
            if (lastHitStart != 0) {
                Log.d(FRAME_TAG, "hit frame interval ms=" + (start - lastHitStart) / 1e6);
                lastHitStart = 0;
            }
            Canvas canvas = holder.lockHardwareCanvas();
            if (canvas != null) {
                try {
                    synchronized (stateLock) {
                        if (!paused && !game.gameOver) {
                            synchronized (touchLock) {
                                if (touchPending) {
                                    game.moveHeroTo(touchX / scale, touchY / scale);
                                    touchPending = false;
                                }
                            }
                            int hpBefore = game.heroAircraft.getHp();
                            game.step();
                            if (gameStateListener != null && (publishedScore != game.score
                                    || publishedGameOver != game.gameOver)) {
                                publishedScore = game.score;
                                publishedGameOver = game.gameOver;
                                gameStateListener.onGameState(publishedScore, publishedGameOver);
                            }
                            if (game.gameOver && !gameOverNotified && gameOverListener != null) {
                                gameOverNotified = true;
                                gameOverListener.onGameOver(game.score);
                            }
                            if (traceHits && !game.gameOver && game.heroAircraft.getHp() < hpBefore) {
                                lastHitStart = start;
                            }
                            scroll = (scroll + 1) % field.height();
                        }
                        drawFrame(canvas);
                    }
                } finally {
                    holder.unlockCanvasAndPost(canvas);
                }
            }
            try {
                long remaining = FRAME_NANOS - (System.nanoTime() - start);
                if (remaining > 0) TimeUnit.NANOSECONDS.sleep(remaining);
            } catch (InterruptedException stopped) {
                return;
            }
        }
    }

    private void drawFrame(Canvas canvas) {
        canvas.drawColor(Color.BLACK);
        canvas.save();
        canvas.scale(scale, scale);
        canvas.save();
        canvas.translate(0, scroll);
        canvas.drawBitmap(ImageManager.background, backgroundCrop, field, null);
        canvas.translate(0, -field.height());
        canvas.drawBitmap(ImageManager.background, backgroundCrop, field, null);
        canvas.restore();

        drawObjects(canvas, game.enemyBullets);
        drawObjects(canvas, game.heroBullets);
        drawObjects(canvas, game.props);
        drawObjects(canvas, game.enemyAircrafts);
        drawObject(canvas, game.heroAircraft);
        canvas.drawText("得分 " + game.score, 12, 28, paint);
        if (game.gameOver) canvas.drawText("游戏结束", field.centerX() - 40, field.centerY(), paint);
        canvas.restore();
    }

    private void drawObjects(Canvas canvas, Iterable<? extends AbstractFlyingObject> objects) {
        for (AbstractFlyingObject object : objects) drawObject(canvas, object);
    }

    private void drawObject(Canvas canvas, AbstractFlyingObject object) {
        Bitmap bitmap = ImageManager.get(object);
        if (bitmap != null) {
            canvas.drawBitmap(bitmap, object.getLocationX() - bitmap.getWidth() / 2f,
                    object.getLocationY() - bitmap.getHeight() / 2f, null);
        }
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
        running = false;
        if (drawThread == null) return;
        drawThread.interrupt();
        try {
            drawThread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        drawThread = null;
    }
}
