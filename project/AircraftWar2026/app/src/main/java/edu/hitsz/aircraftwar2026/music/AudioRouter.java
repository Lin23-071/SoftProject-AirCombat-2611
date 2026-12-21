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
// 职责：纯 Java 音频规则：根据音乐开关、Boss 状态和游戏事件选择播放动作；不持有 Android 播放器。
public final class AudioRouter {
    private boolean musicOn;
    private boolean bossActive;

    // 保存本局音乐开关，Boss 状态由后续游戏事件推进。
    public AudioRouter(boolean musicOn) {
        this.musicOn = musicOn;
    }

    // 只保存背景音乐开关，具体播放器动作由 MusicManager 配合执行。
    public void setMusicOn(boolean musicOn) {
        if (this.musicOn == musicOn) return;
        this.musicOn = musicOn;
    }

    // 读取当前背景音乐开关。
    public boolean isMusicOn() {
        return musicOn;
    }

    // 读取当前是否处在 Boss 战，用于恢复正确曲目。
    public boolean isBossActive() {
        return bossActive;
    }

    /** 开始一局：音乐开则起普通 BGM。 */
    // 音乐打开时返回启动普通背景乐动作，否则不生成背景乐动作。
    public List<AudioAction> start() {
        if (!musicOn) return Collections.emptyList();
        return Collections.singletonList(AudioAction.START_BGM);
    }

    /** 游戏结束：停 BGM，播结束音（结束音属音效，不受音乐开关影响）。 */
    // 清除 Boss 状态，停背景乐并生成结束音效动作；音效不受背景音乐开关限制。
    public List<AudioAction> stop() {
        bossActive = false;
        List<AudioAction> actions = new ArrayList<>();
        actions.add(AudioAction.STOP_BOSS_BGM);
        actions.add(AudioAction.PAUSE_BGM);
        actions.add(AudioAction.PLAY_GAME_OVER);
        return actions;
    }

    /** 把一个游戏事件翻译成动作序列。 */
    // 把 Boss、命中、爆炸、补给及结束事件转换成动作列表，集中维护曲目切换规则。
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
