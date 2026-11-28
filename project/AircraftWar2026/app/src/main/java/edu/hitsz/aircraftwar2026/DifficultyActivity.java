package edu.hitsz.aircraftwar2026;

import android.os.Bundle;
import android.content.Intent;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

public class DifficultyActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_difficulty);

        View.OnClickListener listener = new DifficultyClickListener();
        findViewById(R.id.button_easy).setOnClickListener(listener);
        findViewById(R.id.button_normal).setOnClickListener(listener);
        findViewById(R.id.button_hard).setOnClickListener(listener);
    }

    private class DifficultyClickListener implements View.OnClickListener {
        @Override
        public void onClick(View view) {
            int id = view.getId();
            if (id == R.id.button_easy) {
                startGame("easy");
            } else if (id == R.id.button_normal) {
                startGame("normal");
            } else if (id == R.id.button_hard) {
                startGame("hard");
            }
        }
    }

    private void startGame(String difficulty) {
        SwitchCompat musicSwitch = findViewById(R.id.switch_music);
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("difficulty", difficulty);
        intent.putExtra("music_on", musicSwitch.isChecked());
        startActivity(intent);
    }
}
