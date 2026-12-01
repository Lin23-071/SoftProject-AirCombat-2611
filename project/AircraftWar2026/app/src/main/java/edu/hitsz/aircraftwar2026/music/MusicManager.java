package edu.hitsz.aircraftwar2026.music;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.util.Log;

import edu.hitsz.aircraftwar2026.R;

import java.util.HashSet;
import java.util.Set;

/**
 * 音频门面：A 块（Activity 层）唯一需要认识的类，也是 GameCore 的 AudioSink 实现。
 *
 * 两个 MediaPlayer 分管普通 BGM 与 Boss BGM，避免 MediaPlayer.stop() 后必须重新
 * prepare 的状态机问题（课件第 23 页明确提到）；SoundPool 管短促音效，最多 3 路并发。
 * 所有播放决策交给 {@link AudioRouter}，本类只做「动作 → Android API」的翻译。
 */
public final class MusicManager implements AudioSink {
    private static final String TAG = "AircraftWarAudio";

    private final AudioRouter router;
    private final MediaPlayer bgmPlayer;
    private final MediaPlayer bossPlayer;
    private final SoundPool soundPool;
    private final int soundHit;
    private final int soundExplosion;
    private final int soundSupply;
    private final int soundGameOver;
    private final Set<Integer> loadedSounds = new HashSet<>();
    private final Set<Integer> pendingSounds = new HashSet<>();
    private boolean foreground = true;
    private boolean gameEnded;
    private boolean released;

    /** A 块在 onCreate 里构造，并把它设为 GameCore 的 AudioSink。 */
    public MusicManager(Context context, boolean musicOn) {
        router = new AudioRouter(musicOn);
        bgmPlayer = MediaPlayer.create(context.getApplicationContext(), R.raw.bgm);
        bossPlayer = MediaPlayer.create(context.getApplicationContext(), R.raw.bgm_boss);
        if (bgmPlayer != null) bgmPlayer.setLooping(true);
        if (bossPlayer != null) bossPlayer.setLooping(true);
        if (bgmPlayer == null) Log.e(TAG, "普通背景音乐加载失败");
        if (bossPlayer == null) Log.e(TAG, "Boss 背景音乐加载失败");

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(3).build();
        // load() 异步解码，完成前的第一次音效等到就绪后再播。
        soundPool.setOnLoadCompleteListener((pool, soundId, status) -> {
            if (released) return;
            if (status != 0) {
                pendingSounds.remove(soundId);
                Log.e(TAG, "音效加载失败：" + soundId + ", status=" + status);
                return;
            }
            loadedSounds.add(soundId);
            if (pendingSounds.remove(soundId) && foreground) playSound(soundId);
        });
        soundHit = soundPool.load(context.getApplicationContext(), R.raw.bullet_hit, 1);
        soundExplosion = soundPool.load(context.getApplicationContext(), R.raw.bomb_explosion, 1);
        soundSupply = soundPool.load(context.getApplicationContext(), R.raw.get_supply, 1);
        soundGameOver = soundPool.load(context.getApplicationContext(), R.raw.game_over, 1);
    }

    /** 供 Activity 的「音乐开关」使用：切换时立即生效。 */
    public void setMusicOn(boolean musicOn) {
        if (released) return;
        router.setMusicOn(musicOn);
        if (!musicOn) {
            pauseBgm();
            stopBossBgm();
        } else {
            resumeCurrentBgm();
        }
    }

    /** 新一局开始时调用。 */
    public void startBgm() {
        if (released || gameEnded) return;
        for (AudioAction action : router.start()) apply(action);
    }

    public void pauseForBackground() {
        if (released) return;
        foreground = false;
        pendingSounds.clear();
        pauseBgm();
        if (bossPlayer != null && bossPlayer.isPlaying()) bossPlayer.pause();
        soundPool.autoPause();
    }

    public void resumeForForeground() {
        if (released) return;
        foreground = true;
        if (gameEnded) return;
        soundPool.autoResume();
        resumeCurrentBgm();
    }

    private void resumeCurrentBgm() {
        if (!foreground || gameEnded || !router.isMusicOn()) return;
        if (router.isBossActive()) {
            if (bossPlayer != null && !bossPlayer.isPlaying()) bossPlayer.start();
        } else {
            resumeBgm();
        }
    }

    @Override
    public void cue(AudioCue cue) {
        if (released || gameEnded) return;
        for (AudioAction action : router.route(cue)) apply(action);
        if (cue == AudioCue.GAME_OVER) gameEnded = true;
    }

    private void apply(AudioAction action) {
        switch (action) {
            case START_BGM:
                resumeBgm();
                break;
            case PAUSE_BGM:
                pauseBgm();
                break;
            case RESUME_BGM:
                resumeBgm();
                break;
            case START_BOSS_BGM:
                if (foreground && bossPlayer != null) bossPlayer.start();
                break;
            case STOP_BOSS_BGM:
                stopBossBgm();
                break;
            case PLAY_HIT:
                playSound(soundHit);
                break;
            case PLAY_EXPLOSION:
                playSound(soundExplosion);
                break;
            case PLAY_SUPPLY:
                playSound(soundSupply);
                break;
            case PLAY_GAME_OVER:
                // 结束提示优先于此前尚未加载完成的普通音效。
                pendingSounds.clear();
                playSound(soundGameOver);
                break;
            default:
                break;
        }
    }

    private void pauseBgm() {
        if (bgmPlayer != null && bgmPlayer.isPlaying()) bgmPlayer.pause();
    }

    private void resumeBgm() {
        if (foreground && !gameEnded && router.isMusicOn()
                && bgmPlayer != null && !bgmPlayer.isPlaying()) bgmPlayer.start();
    }

    private void playSound(int soundId) {
        if (!foreground) return;
        if (!loadedSounds.contains(soundId)) {
            pendingSounds.add(soundId);
            return;
        }
        soundPool.play(soundId, 1f, 1f, 1, 0, 1f);
    }

    private void stopBossBgm() {
        if (bossPlayer == null) return;
        if (bossPlayer.isPlaying()) bossPlayer.pause();
        bossPlayer.seekTo(0);
    }

    /** Activity.onDestroy / 退出游戏时调用，释放资源。 */
    public void release() {
        if (released) return;
        released = true;
        pendingSounds.clear();
        soundPool.setOnLoadCompleteListener(null);
        if (bgmPlayer != null) bgmPlayer.release();
        if (bossPlayer != null) bossPlayer.release();
        soundPool.release();
    }
}
