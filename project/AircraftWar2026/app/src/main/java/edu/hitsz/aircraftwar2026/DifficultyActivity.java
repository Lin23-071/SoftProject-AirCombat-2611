package edu.hitsz.aircraftwar2026;

import android.os.Bundle;
import android.content.Intent;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import edu.hitsz.aircraftwar2026.ranking.RankingActivity;
import edu.hitsz.aircraftwar2026.online.OnlineLobbyActivity;
import edu.hitsz.aircraftwar2026.cloud.CloudRankActivity;

// 职责：静态 XML 难度选择页：内部类监听按钮，通过 Intent 传难度和音乐开关；同时提供本地榜、联机和云榜入口。
public class DifficultyActivity extends AppCompatActivity {
    // setContentView 加载静态 XML，然后给入口按钮设置内部类监听器。
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_difficulty);

        View.OnClickListener listener = new DifficultyClickListener();
        findViewById(R.id.button_easy).setOnClickListener(listener);
        findViewById(R.id.button_normal).setOnClickListener(listener);
        findViewById(R.id.button_hard).setOnClickListener(listener);
        findViewById(R.id.button_ranking).setOnClickListener(listener);
        findViewById(R.id.button_online).setOnClickListener(listener);
        findViewById(R.id.button_cloud_ranking).setOnClickListener(listener);
    }

    // 职责：难度页按钮内部类监听器：按按钮 ID 分派单机难度或其他页面入口，使用指导书的基于监听处理方式。
    private class DifficultyClickListener implements View.OnClickListener {
        // 难度页按钮内部类监听器：按按钮 ID 分派单机难度或其他页面入口，使用指导书的基于监听处理方式。
        @Override
        public void onClick(View view) {
            int id = view.getId();
            if (id == R.id.button_easy) {
                startGame("easy");
            } else if (id == R.id.button_normal) {
                startGame("normal");
            } else if (id == R.id.button_hard) {
                startGame("hard");
            } else if(id == R.id.button_online){
                Intent intent = new Intent(
                        DifficultyActivity.this,
                        OnlineLobbyActivity.class
                );
                SwitchCompat musicSwitch = findViewById(R.id.switch_music);
                intent.putExtra("music_on", musicSwitch.isChecked());
                startActivity(intent);

            } else if (id == R.id.button_cloud_ranking) {
                startActivity(new Intent(DifficultyActivity.this, CloudRankActivity.class));
            } else if (id == R.id.button_ranking) {
                Intent intent = new Intent(
                        DifficultyActivity.this,
                        RankingActivity.class
                );
                intent.putExtra(RankingActivity.EXTRA_DIFFICULTY, "normal");
                startActivity(intent);
            }
        }
    }

    // 读取音乐开关，通过显式 Intent 把 difficulty 和 music_on 传给单机 MainActivity。
    private void startGame(String difficulty) {
        SwitchCompat musicSwitch = findViewById(R.id.switch_music);
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("difficulty", difficulty);
        intent.putExtra("music_on", musicSwitch.isChecked());
        startActivity(intent);
    }
}
