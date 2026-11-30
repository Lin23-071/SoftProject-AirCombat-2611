package edu.hitsz.aircraftwar2026.music;

/**
 * 音频输出接口：GameCore 只依赖它发事件，不认识 MediaPlayer / SoundPool。
 * 这样游戏逻辑保持纯 Java 可单测，Android 适配层单独实现。
 */
public interface AudioSink {
    void cue(AudioCue cue);
}
