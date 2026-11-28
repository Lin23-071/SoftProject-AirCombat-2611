package edu.hitsz.aircraftwar2026.music;

/**
 * 音频路由结果：AudioRouter 把 AudioCue 翻译成一串可执行的动作。
 * 纯 Java 枚举，MusicManager 负责把这些动作落到 MediaPlayer / SoundPool。
 */
public enum AudioAction {
    START_BGM,
    PAUSE_BGM,
    RESUME_BGM,
    START_BOSS_BGM,
    STOP_BOSS_BGM,
    PLAY_HIT,
    PLAY_EXPLOSION,
    PLAY_SUPPLY,
    PLAY_GAME_OVER
}
