package edu.hitsz.aircraftwar2026;

import android.os.Bundle;
import android.view.MotionEvent;

import androidx.appcompat.app.AppCompatActivity;

/**
 * 入口 Activity：承载游戏 SurfaceView，并把触摸事件转成英雄机坐标。
 * 当前仅 ACTION_DOWN / ACTION_MOVE 更新位置；难度选择页留待实验三。
 */
public class MainActivity extends AppCompatActivity {

    private MySurfaceView gameView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gameView = new MySurfaceView(this);
        setContentView(gameView);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                gameView.x = event.getX();
                gameView.y = event.getY();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
