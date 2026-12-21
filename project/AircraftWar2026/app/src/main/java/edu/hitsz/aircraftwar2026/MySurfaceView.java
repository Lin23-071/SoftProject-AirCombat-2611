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
// 职责：Android 游戏运行与绘制层：触摸事件暂存输入，独立游戏线程推进 GameCore 并绘制 Canvas；负责逻辑坐标与屏幕像素转换。联机时只发布分数和结束标记，不把可变游戏对象交给网络层。
public class MySurfaceView extends SurfaceView implements SurfaceHolder.Callback, Runnable {
    private static final long FRAME_NANOS = TimeUnit.MILLISECONDS.toNanos(GameCore.STEP_MILLIS);
    private static final String FRAME_TAG = "AircraftWarFrames";
    // 保护游戏对象、暂停和回调接线。涉及两把锁时保持先 stateLock 后 touchLock 的顺序。
    private final Object stateLock = new Object();
    // UI 线程只发布最近的触点，游戏线程在下一次逻辑更新前读取。
    private final Object touchLock = new Object();
    private float touchX, touchY;
    private boolean touchPending;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect backgroundCrop = new Rect();
    private final Rect field = new Rect();
    // Surface 回调线程写、游戏线程读的停止信号，volatile 保证可见。
    private volatile boolean running;
    private Thread drawThread;
    private GameCore game;
    private AudioSink audioSink;
    private OnGameOverListener gameOverListener;
    private OnGameStateListener gameStateListener;
    // 哨兵值确保首次快照必发；后续只在分数或结束状态变化时通知，避免每帧发送网络消息。
    private int publishedScore = Integer.MIN_VALUE;
    private boolean publishedGameOver;
    private boolean gameOverNotified;
    private boolean paused = true;
    private String difficulty;
    // 屏幕像素与逻辑坐标的比例；触摸用除法还原，绘图使用 Canvas 缩放保持一致。
    private float scale;
    private int scroll;

    // 单机结束回调：发送最终分数，MainActivity 再通过 Handler 处理弹窗。
    public interface OnGameOverListener {
        void onGameOver(int score);
    }

    /** Called on the game thread with values only, never mutable game collections. */
    // 联机值快照回调：在游戏线程调用，调用方必须转到主线程再更新界面。
    public interface OnGameStateListener {
        void onGameState(int score, boolean gameOver);
    }

    // 设置联机快照接收者并重置已发布状态；回调来自游戏线程，接收者须转主线程再操作网络页面。
    public void setOnGameStateListener(OnGameStateListener listener) {
        synchronized (stateLock) {
            gameStateListener = listener;
            publishedScore = Integer.MIN_VALUE;
            publishedGameOver = false;
        }
    }

    // 设置单机结束通知；与联机快照回调独立，避免将两条页面路径混在一起。
    public void setOnGameOverListener(OnGameOverListener listener) {
        synchronized (stateLock) {
            gameOverListener = listener;
        }
    }

    // 在状态锁内切换暂停并清理待处理触摸，暂停期间不推进游戏时间。
    public void setPaused(boolean paused) {
        synchronized (stateLock) {
            this.paused = paused;
            synchronized (touchLock) {
                touchPending = false;
            }
        }
    }

    // 支持代码创建与 XML 属性创建；设置初始难度后统一初始化 Surface 回调和画笔。
    public MySurfaceView(Context context) {
        this(context, "normal");
    }

    // 支持代码创建与 XML 属性创建；设置初始难度后统一初始化 Surface 回调和画笔。
    public MySurfaceView(Context context, String difficulty) {
        super(context);
        this.difficulty = difficulty;
        initialize();
    }

    // 支持代码创建与 XML 属性创建；设置初始难度后统一初始化 Surface 回调和画笔。
    public MySurfaceView(Context context, AttributeSet attributes) {
        super(context, attributes);
        this.difficulty = "normal";
        initialize();
    }

    // 在游戏核心首次创建前设置难度，支持静态 XML 创建的 SurfaceView 后续接收 Intent 参数。
    public void setDifficulty(String difficulty) {
        this.difficulty = difficulty;
    }

    // 接入或移除音频事件接收端，已有 GameCore 时同步更新；使用状态锁与游戏线程协调。
    public void setAudioSink(AudioSink audioSink) {
        synchronized (stateLock) {
            this.audioSink = audioSink;
            if (game != null) game.setAudioSink(audioSink);
        }
    }

    // 初始化绘制画笔、SurfaceHolder 回调和可接收触摸等公共设置，供各构造入口复用。
    private void initialize() {
        getHolder().addCallback(this);
        paint.setColor(Color.WHITE);
        paint.setTextSize(20);
        paint.setShadowLayer(2, 1, 1, Color.BLACK);
    }

    // UI 线程只保存最新触摸位置；不在这里直接修改游戏对象，避免与绘制线程竞争。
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

    // Surface 创建后加载图片缓存，准备后续游戏对象尺寸和绘制资源。
    @Override
    public void surfaceCreated(@NonNull SurfaceHolder holder) {
        ImageManager.load(getContext());
    }

    // 计算屏幕到逻辑坐标的缩放、边界与背景裁剪；首次创建 GameCore，并只启动一条游戏绘制线程。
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

    // 游戏线程循环：按锁读取触摸并转换坐标，推进 GameCore，发布变化快照，绘制后归还 Canvas；按剩余帧预算等待。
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
                            game.step(); //更新得分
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

    // 在缩放后的逻辑坐标中连续画两张背景实现滚动，再绘制对象、英雄机及得分提示。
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

    // 遍历一组飞行物并交给 drawObject 绘制，避免各对象集合重复写绘图代码。
    private void drawObjects(Canvas canvas, Iterable<? extends AbstractFlyingObject> objects) {
        for (AbstractFlyingObject object : objects) drawObject(canvas, object);
    }

    // 按对象中心坐标和图片宽高换算左上角，绘制对应 Bitmap。
    private void drawObject(Canvas canvas, AbstractFlyingObject object) {
        Bitmap bitmap = ImageManager.get(object);
        if (bitmap != null) {
            canvas.drawBitmap(bitmap, object.getLocationX() - bitmap.getWidth() / 2f,
                    object.getLocationY() - bitmap.getHeight() / 2f, null);
        }
    }

    // 停止循环、打断并等待旧绘制线程退出，避免 Surface 重建后同时存在两条游戏线程。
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
