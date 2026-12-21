package edu.hitsz.aircraftwar2026.music;

/**
 * 游戏逻辑层发出的音频事件。纯 Java 枚举，不依赖 Android SDK，
 * 因此 GameCore 可在 JVM 单测里验证「什么时机发了什么声音请求」。
 */
// 职责：游戏音频事件枚举：GameCore 只报告发生了命中、拾取或 Boss 出现等事件，不直接依赖播放器。
public enum AudioCue {
    // 子弹命中事件。
    HIT,
    // 击毁或炸弹爆炸事件。
    EXPLOSION,
    // 拾取补给道具事件。
    SUPPLY,
    // 本机游戏结束事件。
    GAME_OVER,
    // Boss 出现，背景乐切换到 Boss 曲目。
    BOSS_APPEAR,
    // Boss 被击败，背景乐恢复普通曲目。
    BOSS_DEFEATED
}
