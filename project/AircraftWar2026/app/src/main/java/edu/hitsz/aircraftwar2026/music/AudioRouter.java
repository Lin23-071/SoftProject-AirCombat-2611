package edu.hitsz.aircraftwar2026.music;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 纯 Java 音频决策层：按「音乐开关状态 + Boss 是否在场」把游戏事件翻译成播放动作。
 *
 * 拆出这一层的目的：BGM 切换规则（Boss 出现暂停游戏 BGM、消失后恢复）是
 * 可测的业务逻辑，不应该埋在 MediaPlayer 调用里。单测直接验证动作序列，
 * 不需要 Android 环境。
 */
public final class AudioRouter {
    private boolean musicOn;
    private boolean bossActive;

    public AudioRouter(boolean musicOn) {
        this.musicOn = musicOn;
    }

    public void setMusicOn(boolean musicOn) {
        if (this.musicOn == musicOn) return;
        this.musicOn = musicOn;
    }

    public boolean isMusicOn() {
        return musicOn;
    }

    public boolean isBossActive() {
        return bossActive;
    }

    /** 开始一局：音乐开则起普通 BGM。 */
    public List<AudioAction> start() {
        if (!musicOn) return Collections.emptyList();
        return Collections.singletonList(AudioAction.START_BGM);
    }

    /** 游戏结束：停 BGM，播结束音（结束音属音效，不受音乐开关影响）。 */
    public List<AudioAction> stop() {
        bossActive = false;
        List<AudioAction> actions = new ArrayList<>();
        actions.add(AudioAction.STOP_BOSS_BGM);
        actions.add(AudioAction.PAUSE_BGM);
        actions.add(AudioAction.PLAY_GAME_OVER);
        return actions;
    }

    /** 把一个游戏事件翻译成动作序列。 */
    public List<AudioAction> route(AudioCue cue) {
        if (cue == null) return Collections.emptyList();
        List<AudioAction> actions = new ArrayList<>();
        switch (cue) {
            case BOSS_APPEAR:
                if (bossActive) return Collections.emptyList();
                bossActive = true;
                if (musicOn) {
                    actions.add(AudioAction.PAUSE_BGM);
                    actions.add(AudioAction.START_BOSS_BGM);
                }
                break;
            case BOSS_DEFEATED:
                if (!bossActive) return Collections.emptyList();
                bossActive = false;
                if (musicOn) {
                    actions.add(AudioAction.STOP_BOSS_BGM);
                    actions.add(AudioAction.RESUME_BGM);
                }
                break;
            case HIT:
                actions.add(AudioAction.PLAY_HIT);
                break;
            case EXPLOSION:
                actions.add(AudioAction.PLAY_EXPLOSION);
                break;
            case SUPPLY:
                actions.add(AudioAction.PLAY_SUPPLY);
                break;
            case GAME_OVER:
                actions.addAll(stop());
                break;
            default:
                break;
        }
        return actions;
    }
}
