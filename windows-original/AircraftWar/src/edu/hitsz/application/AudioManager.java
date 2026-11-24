package edu.hitsz.application;

import javax.sound.sampled.*;
import java.io.*;
import java.util.concurrent.ConcurrentHashMap;

public class AudioManager {

    private static AudioManager instance;
    private ConcurrentHashMap<String, Clip> playingClips;

    // 音频文件路径（src/edu/hitsz/videos/ 目录下）
    private static final String BGM_PATH = "src/videos/bgm.wav";
    private static final String BOSS_BGM_PATH = "src/videos/bgm_boss.wav";
    private static final String BULLET_HIT_PATH = "src/videos/bullet_hit.wav";
    private static final String BOMB_EXPLOSION_PATH = "src/videos/bomb_explosion.wav";
    private static final String PROP_GET_PATH = "src/videos/get_supply.wav";
    private static final String GAME_OVER_PATH = "src/videos/game_over.wav";

    private AudioManager() {
        playingClips = new ConcurrentHashMap<>();
    }

    public static synchronized AudioManager getInstance() {
        if (instance == null) {
            instance = new AudioManager();
        }
        return instance;
    }

    public void playBgm() {
        playLoop(BGM_PATH, "bgm");
    }

    public void stopBgm() {
        stop("bgm");
    }

    public void playBossBgm() {
        playLoop(BOSS_BGM_PATH, "boss_bgm");
    }

    public void stopBossBgm() {
        stop("boss_bgm");
    }

    public void playBulletHit() {
        playOnce(BULLET_HIT_PATH);
    }

    public void playBombExplosion() {
        playOnce(BOMB_EXPLOSION_PATH);
    }

    public void playPropGet() {
        playOnce(PROP_GET_PATH);
    }

    public void playGameOver() {
        playOnce(GAME_OVER_PATH);
    }

    private void playLoop(String filePath, String id) {
        try {
            stop(id);
            File file = new File(filePath);
            if (!file.exists()) {
                return;
            }
            AudioInputStream audioStream = AudioSystem.getAudioInputStream(file);
            Clip clip = AudioSystem.getClip();
            clip.open(audioStream);
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            clip.start();
            playingClips.put(id, clip);
        } catch (Exception e) {
            System.err.println("播放音频失败: " + filePath);
        }
    }

    private void playOnce(String filePath) {
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                return;
            }
            AudioInputStream audioStream = AudioSystem.getAudioInputStream(file);
            Clip clip = AudioSystem.getClip();
            clip.open(audioStream);
            clip.start();
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    clip.close();
                }
            });
        } catch (Exception e) {
            System.err.println("播放音频失败: " + filePath);
        }
    }

    private void stop(String id) {
        Clip clip = playingClips.remove(id);
        if (clip != null && clip.isRunning()) {
            clip.stop();
            clip.close();
        }
    }

    public void stopAll() {
        for (String id : playingClips.keySet()) {
            stop(id);
        }
    }
}