package edu.hitsz.aircraftwar2026.online;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import edu.hitsz.aircraftwar2026.MySurfaceView;
import edu.hitsz.aircraftwar2026.R;
import edu.hitsz.aircraftwar2026.music.MusicManager;
import edu.hitsz.aircraftwar2026.network.MatchStart;

/** Owns the online game's views and audio, while the Activity retains the socket. */
public final class OnlineGameScreen {
    private final MySurfaceView gameView;
    private final TextView status;
    private final TextView opponent;
    private final View root;
    private final MusicManager music;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean startedMusic;
    private boolean localFinished;
    private boolean interrupted;
    private boolean closed;

    public interface SnapshotListener {
        void onSnapshot(int score, boolean ended);
    }

    public OnlineGameScreen(View root, MatchStart match, boolean musicOn,
                            Runnable onExit, SnapshotListener listener) {
        this.root = root;
        gameView = root.findViewById(R.id.online_game_view);
        status = root.findViewById(R.id.text_online_match_status);
        opponent = root.findViewById(R.id.text_online_opponent);
        gameView.setDifficulty(match.difficulty);
        TextView title = root.findViewById(R.id.text_online_match);
        title.setText(root.getContext().getString(R.string.online_match_title,
                match.roomCode, match.matchId));
        root.findViewById(R.id.button_online_game_exit)
                .setOnClickListener(new ExitClickListener(onExit));
        music = new MusicManager(root.getContext(), musicOn);
        gameView.setAudioSink(cue -> handler.post(() -> {
            if (!closed && !interrupted) {
                music.cue(cue);
            }
        }));
        gameView.setOnGameStateListener((score, ended) -> handler.post(() -> {
            if (closed || interrupted || localFinished) {
                return;
            }
            if (ended) {
                localFinished = true;
                gameView.setPaused(true);
            }
            listener.onSnapshot(score, ended);
        }));
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    public void renderMatch(OnlineMatchState state) {
        if (closed || interrupted) return;
        if (state.opponentKnown()) {
            String suffix = root.getContext().getString(state.opponentEnded()
                    ? R.string.online_opponent_ended : R.string.online_opponent_playing);
            opponent.setText(root.getContext().getString(R.string.online_opponent_score,
                    state.opponentScore(), suffix));
        }
        if (state.result() != null) {
            localFinished = true;
            gameView.setPaused(true);
            music.pauseForBackground();
            status.setText(R.string.online_result_received);
        } else if (state.localEnded()) {
            status.setText(root.getContext().getString(state.opponentEnded()
                    ? R.string.online_both_over_waiting : R.string.online_local_over_waiting,
                    state.localScore()));
        } else if (state.opponentEnded()) {
            status.setText(R.string.online_opponent_over_continue);
        } else {
            status.setText(R.string.online_match_playing);
        }
    }

    private static final class ExitClickListener implements View.OnClickListener {
        private final Runnable onExit;

        private ExitClickListener(Runnable onExit) {
            this.onExit = onExit;
        }

        @Override public void onClick(View view) {
            onExit.run();
        }
    }

    public void resume() {
        if (closed || interrupted || localFinished) {
            return;
        }
        gameView.setPaused(false);
        if (!startedMusic) {
            music.startBgm();
            startedMusic = true;
        } else {
            music.resumeForForeground();
        }
    }

    public void interrupt(String reason) {
        if (closed) {
            return;
        }
        interrupted = true;
        gameView.setPaused(true);
        music.pauseForBackground();
        status.setText(reason);
    }

    public void showStatus(String text) {
        if (!closed && !interrupted && !localFinished) {
            status.setText(text);
        }
    }

    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        gameView.setPaused(true);
        gameView.setAudioSink(null);
        gameView.setOnGameStateListener(null);
        handler.removeCallbacksAndMessages(null);
        music.release();
    }
}
