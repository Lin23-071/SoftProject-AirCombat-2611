package edu.hitsz.aircraftwar2026.music;

/**
 * 音频输出接口：GameCore 只依赖它发事件，不认识 MediaPlayer / SoundPool。
 * 这样游戏逻辑保持纯 Java 可单测，Android 适配层单独实现。
 */
// 职责：音频事件接收接口：让纯 Java 游戏逻辑与 Android 播放实现分离，未接播放器也能运行逻辑。
public interface AudioSink {
    // 接收一个游戏事件，具体实现决定播放什么；调用方仍需遵守实现的线程要求。
    void cue(AudioCue cue);
}
