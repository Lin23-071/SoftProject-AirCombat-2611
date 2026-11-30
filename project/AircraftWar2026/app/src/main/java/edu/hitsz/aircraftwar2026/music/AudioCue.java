package edu.hitsz.aircraftwar2026.music;

/**
 * 游戏逻辑层发出的音频事件。纯 Java 枚举，不依赖 Android SDK，
 * 因此 GameCore 可在 JVM 单测里验证「什么时机发了什么声音请求」。
 */
public enum AudioCue {
    HIT,
    EXPLOSION,
    SUPPLY,
    GAME_OVER,
    BOSS_APPEAR,
    BOSS_DEFEATED
}
