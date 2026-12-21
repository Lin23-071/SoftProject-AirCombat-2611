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
// 职责：联机游戏画面与音频的包装层：配置 MySurfaceView，将游戏线程的分数快照送回主线程，展示对手和等待状态。连接和协议仍归 OnlineLobbyActivity。
public final class OnlineGameScreen {
    private final MySurfaceView gameView;
    private final TextView status;
    private final TextView opponent;
    private final View root;
    private final MusicManager music;
    // 游戏回调来自绘制线程；handler.post 后才更新页面、音频并回传 Activity。
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean startedMusic;
    // 本机已死亡后不恢复游戏；interrupted 表示异常中断，closed 表示资源已释放。
    private boolean localFinished;
    private boolean interrupted;
    private boolean closed;

    // 职责：主线程接收游戏值快照的接口，由联机 Activity 决定是否上传新的状态。
    public interface SnapshotListener {
        void onSnapshot(int score, boolean ended);
    }

    //	初始化游戏视图、难度、音频及监听器。 绑定静态游戏布局、START 难度和音频，安装退出及分数快照回调，Socket 仍由 Activity 持有。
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
        // 游戏线程只提交音频事件，播放器操作交给主线程，避免阻塞游戏帧。
        gameView.setAudioSink(cue -> handler.post(() -> {
            if (!closed && !interrupted) {
                music.cue(cue);
            }
        }));
        // 只跨线程传递分数和结束两个值，绝不直接共享敌机、子弹等可变集合。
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
        // 按状态栏、导航栏和刘海区调整内边距，顶部返回箭头不被系统区域挡住。
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    // 更新对手分数和对战状态；本机死亡后暂停本机画面并等待服务端结果，不主动判胜负。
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

    // 职责：游戏返回入口：调用外部传入的退出动作，不自行管理 Socket。
    private static final class ExitClickListener implements View.OnClickListener {
        private final Runnable onExit;

        // 保存外部传入的退出动作，点击时调用。
        private ExitClickListener(Runnable onExit) {
            this.onExit = onExit;
        }

        // 游戏返回入口：调用外部传入的退出动作，不自行管理 Socket。
        @Override public void onClick(View view) {
            onExit.run();
        }
    }

    //启动或恢复游戏和音乐（仅在未关闭、未中断、未死亡时）；首次开始背景乐，以后走恢复接口。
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

    // 对战中断时暂停游戏和音乐，并显示原因。
    public void interrupt(String reason) {
        if (closed) {
            return;
        }
        interrupted = true;
        gameView.setPaused(true);
        music.pauseForBackground();
        status.setText(reason);
    }

    // 只在正常对战中显示一般提示，避免覆盖已死亡等待或中断文案。
    public void showStatus(String text) {
        if (!closed && !interrupted && !localFinished) {
            status.setText(text);
        }
    }

    // 幂等释放画面：暂停、移除音频和快照监听、取消主线程待办并释放播放器。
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
