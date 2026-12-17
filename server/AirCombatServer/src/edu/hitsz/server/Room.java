package edu.hitsz.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Two-player room state machine: WAIT_JOIN -> WAIT_READY -> PLAYING -> SETTLED. */
public final class Room {
    public enum Phase { WAIT_JOIN, WAIT_READY, PLAYING, SETTLED }

    public final String roomCode;
    public final String difficulty;
    public String matchId;
    public Phase phase = Phase.WAIT_JOIN;

    private final Map<String, Session> members = new LinkedHashMap<>();
    private final Set<String> ready = new LinkedHashSet<>();
    private final Set<String> ended = new LinkedHashSet<>();
    private final Map<String, Integer> scores = new LinkedHashMap<>();
    private final Map<String, Integer> finalScores = new LinkedHashMap<>();
    private final Map<String, Long> sequences = new LinkedHashMap<>();
    private boolean resultSent;

    public Room(String roomCode, String difficulty) {
        this.roomCode = roomCode;
        this.difficulty = difficulty;
    }

    public void add(Session session, String playerId) {
        if (members.size() >= 2) {
            throw new IllegalStateException("房间已满");
        }
        session.bindPlayerId(playerId);
        members.put(playerId, session);
        scores.put(playerId, 0);
        sequences.put(playerId, -1L);
        phase = members.size() == 2 ? Phase.WAIT_READY : Phase.WAIT_JOIN;
    }

    public List<String> playerIds() {
        return new ArrayList<>(members.keySet());
    }

    public int size() {
        return members.size();
    }

    public boolean has(String playerId) {
        return playerId != null && members.containsKey(playerId);
    }

    public Session session(String playerId) {
        return members.get(playerId);
    }

    public List<Session> others(String playerId) {
        List<Session> result = new ArrayList<>();
        for (Map.Entry<String, Session> entry : members.entrySet()) {
            if (!entry.getKey().equals(playerId)) {
                result.add(entry.getValue());
            }
        }
        return result;
    }

    public List<Session> allSessions() {
        return new ArrayList<>(members.values());
    }

    public boolean isReady(String playerId) {
        return ready.contains(playerId);
    }

    public void markReady(String playerId) {
        ready.add(playerId);
    }

    public boolean bothReady() {
        return members.size() == 2 && ready.size() == 2;
    }

    public void beginMatch(String matchId) {
        if (phase != Phase.WAIT_READY || !bothReady()) {
            throw new IllegalStateException("尚未满足开局条件");
        }
        this.matchId = matchId;
        this.phase = Phase.PLAYING;
    }

    /** Accepts only strictly increasing seq and non-decreasing score from a player still in the match. */
    public boolean acceptScore(String playerId, int score, long seq, boolean gameOver) {
        if (phase != Phase.PLAYING || !has(playerId) || ended.contains(playerId)
                || seq <= sequences.get(playerId) || score < scores.get(playerId)) {
            return false;
        }
        sequences.put(playerId, seq);
        scores.put(playerId, score);
        if (gameOver) {
            ended.add(playerId);
            finalScores.put(playerId, score);
        }
        return true;
    }

    public boolean bothEnded() {
        return phase == Phase.PLAYING && ended.size() == 2;
    }

    public int finalScore(String playerId) {
        return finalScores.getOrDefault(playerId, scores.getOrDefault(playerId, 0));
    }

    public String winnerId() {
        List<String> ids = playerIds();
        int first = finalScore(ids.get(0));
        int second = finalScore(ids.get(1));
        if (first == second) {
            return null;
        }
        return first > second ? ids.get(0) : ids.get(1);
    }

    public boolean isResultSent() {
        return resultSent;
    }

    public void settle() {
        if (resultSent) {
            throw new IllegalStateException("结果已广播，不能重复结算");
        }
        resultSent = true;
        phase = Phase.SETTLED;
    }
}
