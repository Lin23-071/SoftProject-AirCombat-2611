package edu.hitsz.aircraftwar2026.music;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;

import edu.hitsz.aircraftwar2026.R;

import java.util.List;

/**
 * 音频门面：A 块（Activity 层）唯一需要认识的类，也是 GameCore 的 AudioSink 实现。
 *
 * 两个 MediaPlayer 分管普通 BGM 与 Boss BGM，避免 MediaPlayer.stop() 后必须重新
 * prepare 的状态机问题（课件第 23 页明确提到）；SoundPool 管短促音效，最多 3 路并发。
 * 所有播放决策交给 {@link AudioRouter}，本类只做「动作 → Android API」的翻译。
 */
public final class MusicManager implements AudioSink {

    private final AudioRouter router;
    private final MediaPlayer bgmPlayer;
    private final MediaPlayer bossPlayer;
    private final SoundPool soundPool;
    private final int soundHit;
    private final int soundExplosion;
    private final int soundSupply;
    private final int soundGameOver;

    /** A 块在 onCreate 里构造，并把它设为 GameCore 的 AudioSink。 */
    public MusicManager(Context context, boolean musicOn) {
        router = new AudioRouter(musicOn);
        bgmPlayer = MediaPlayer.create(context.getApplicationContext(), R.raw.bgm);
        bossPlayer = MediaPlayer.create(context.getApplicationContext(), R.raw.bgm_boss);
        if (bgmPlayer != null) bgmPlayer.setLooping(true);
        if (bossPlayer != null) bossPlayer.setLooping(true);

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder().setAudioAttributes(attrs).setMaxStreams(3).build();
        soundHit = soundPool.load(context.getApplicationContext(), R.raw.bullet_hit, 1);
        soundExplosion = soundPool.load(context.getApplicationContext(), R.raw.bomb_explosion, 1);
        soundSupply = soundPool.load(context.getApplicationContext(), R.raw.get_supply, 1);
        soundGameOver = soundPool.load(context.getApplicationContext(), R.raw.game_over, 1);
    }

    /** 供 Activity 的「音乐开关」使用：切换时立即生效。 */
    public void setMusicOn(boolean musicOn) {
        router.setMusicOn(musicOn);
        if (!musicOn) {
            pauseBgm();
            stopBossBgm();
        } else if (!router.isBossActive()) {
            resumeBgm();
        }
    }

    /** 新一局开始时调用。 */
    public void startBgm() {
        for (AudioAction action : router.start()) apply(action);
    }

    public void pauseForBackground() {
        pauseBgm();
        if (bossPlayer != null && bossPlayer.isPlaying()) bossPlayer.pause();
        soundPool.autoPause();
    }

    public void resumeForForeground() {
        soundPool.autoResume();
        if (!router.isMusicOn()) return;
        if (router.isBossActive()) {
            if (bossPlayer != null && !bossPlayer.isPlaying()) bossPlayer.start();
        } else {
            resumeBgm();
        }
    }

    @Override
    public void cue(AudioCue cue) {
        for (AudioAction action : router.route(cue)) apply(action);
    }

    private void apply(AudioAction action) {
        switch (action) {
            case START_BGM:
                if (bgmPlayer != null) bgmPlayer.start();
                break;
            case PAUSE_BGM:
                pauseBgm();
                break;
            case RESUME_BGM:
                resumeBgm();
                break;
            case START_BOSS_BGM:
                if (bossPlayer != null) bossPlayer.start();
                break;
            case STOP_BOSS_BGM:
                stopBossBgm();
                break;
            case PLAY_HIT:
                soundPool.play(soundHit, 1f, 1f, 0, 0, 1f);
                break;
            case PLAY_EXPLOSION:
                soundPool.play(soundExplosion, 1f, 1f, 0, 0, 1f);
                break;
            case PLAY_SUPPLY:
                soundPool.play(soundSupply, 1f, 1f, 0, 0, 1f);
                break;
            case PLAY_GAME_OVER:
                soundPool.play(soundGameOver, 1f, 1f, 0, 0, 1f);
                break;
            default:
                break;
        }
    }

    private void pauseBgm() {
        if (bgmPlayer != null && bgmPlayer.isPlaying()) bgmPlayer.pause();
    }

    private void resumeBgm() {
        if (router.isMusicOn() && bgmPlayer != null && !bgmPlayer.isPlaying()) bgmPlayer.start();
    }

    private void stopBossBgm() {
        if (bossPlayer == null) return;
        if (bossPlayer.isPlaying()) bossPlayer.pause();
        bossPlayer.seekTo(0);
    }

    /** Activity.onDestroy / 退出游戏时调用，释放资源。 */
    public void release() {
        if (bgmPlayer != null) bgmPlayer.release();
        if (bossPlayer != null) bossPlayer.release();
        soundPool.release();
    }
}
