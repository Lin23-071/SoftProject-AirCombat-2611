package edu.hitsz.aircraftwar2026.music;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

/** 纯 Java 单测：验证 BGM 切换规则，不需要 Android 运行环境。 */
public class AudioRouterTest {

    @Test public void musicOffStartsNothingButSfxStillRoutes() {
        AudioRouter router = new AudioRouter(false);
        assertEquals(Collections.emptyList(), router.start());
        assertEquals(Collections.singletonList(AudioAction.PLAY_HIT), router.route(AudioCue.HIT));
    }

    @Test public void bossAppearPausesBgmAndStartsBossTrack() {
        AudioRouter router = new AudioRouter(true);
        assertEquals(Collections.singletonList(AudioAction.START_BGM), router.start());
        assertEquals(Arrays.asList(AudioAction.PAUSE_BGM, AudioAction.START_BOSS_BGM),
                router.route(AudioCue.BOSS_APPEAR));
        assertTrue(router.isBossActive());
    }

    @Test public void bossDefeatStopsBossTrackAndResumesBgm() {
        AudioRouter router = new AudioRouter(true);
        router.route(AudioCue.BOSS_APPEAR);
        assertEquals(Arrays.asList(AudioAction.STOP_BOSS_BGM, AudioAction.RESUME_BGM),
                router.route(AudioCue.BOSS_DEFEATED));
        assertFalse(router.isBossActive());
    }

    @Test public void duplicateBossCueIsIgnored() {
        AudioRouter router = new AudioRouter(true);
        router.route(AudioCue.BOSS_APPEAR);
        assertEquals(Collections.emptyList(), router.route(AudioCue.BOSS_APPEAR));
        router.route(AudioCue.BOSS_DEFEATED);
        assertEquals(Collections.emptyList(), router.route(AudioCue.BOSS_DEFEATED));
    }

    @Test public void switchingMusicOffMidBossStopsBgmButKeepsBossState() {
        AudioRouter router = new AudioRouter(true);
        router.route(AudioCue.BOSS_APPEAR);
        router.setMusicOn(false);
        assertFalse(router.isMusicOn());
        assertEquals(Collections.emptyList(), router.route(AudioCue.BOSS_DEFEATED));
    }

    @Test public void gameOverStopsAllBgmAndPlaysEndSfx() {
        AudioRouter router = new AudioRouter(true);
        router.route(AudioCue.BOSS_APPEAR);
        List<AudioAction> actions = router.route(AudioCue.GAME_OVER);
        assertEquals(Arrays.asList(AudioAction.STOP_BOSS_BGM, AudioAction.PAUSE_BGM,
                AudioAction.PLAY_GAME_OVER), actions);
        assertFalse(router.isBossActive());
    }

    @Test public void explosionAndSupplyAreSfxOnly() {
        AudioRouter router = new AudioRouter(true);
        assertEquals(Collections.singletonList(AudioAction.PLAY_EXPLOSION),
                router.route(AudioCue.EXPLOSION));
        assertEquals(Collections.singletonList(AudioAction.PLAY_SUPPLY),
                router.route(AudioCue.SUPPLY));
        assertTrue(router.isBossActive() == false);
    }
}
