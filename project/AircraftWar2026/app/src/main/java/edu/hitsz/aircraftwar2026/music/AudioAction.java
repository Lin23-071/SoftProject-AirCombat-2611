package edu.hitsz.aircraftwar2026.music;

/**
 * 音频路由结果：AudioRouter 把 AudioCue 翻译成一串可执行的动作。
 * 纯 Java 枚举，MusicManager 负责把这些动作落到 MediaPlayer / SoundPool。
 */
// 职责：音频执行动作枚举：由 AudioRouter 决定，MusicManager 将动作转换为 MediaPlayer 或 SoundPool 调用。
public enum AudioAction {
    // 开始普通背景音乐。
    START_BGM,
    // 暂停普通背景音乐并保留进度。
    PAUSE_BGM,
    // 恢复普通背景音乐。
    RESUME_BGM,
    // 开始 Boss 背景音乐。
    START_BOSS_BGM,
    // 停止当前 Boss 曲目并准备下次从头播放。
    STOP_BOSS_BGM,
    // 播放命中短音效。
    PLAY_HIT,
    // 播放爆炸短音效。
    PLAY_EXPLOSION,
    // 播放拾取短音效。
    PLAY_SUPPLY,
    // 播放结束短音效。
    PLAY_GAME_OVER
}
