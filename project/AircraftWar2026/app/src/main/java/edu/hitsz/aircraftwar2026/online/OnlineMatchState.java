package edu.hitsz.aircraftwar2026.online;

import edu.hitsz.aircraftwar2026.network.MatchStart;
import edu.hitsz.aircraftwar2026.network.MatchResult;

/** Main-thread-owned score and ending rules, independently testable without Android. */
public final class OnlineMatchState {
    public static final class LocalUpdate {
        public final int score;
        public final boolean ended;
        public final long seq;

        private LocalUpdate(int score, boolean ended, long seq) {
            this.score = score;
            this.ended = ended;
            this.seq = seq;
        }
    }

    public final MatchStart start;
    public final String selfId;
    public final String opponentId;
    private int localScore;
    private int opponentScore;
    private long localSeq;
    private long opponentSeq = -1;
    private boolean localPublished;
    private boolean localEnded;
    private boolean opponentEnded;
    private boolean aborted;
    private MatchResult result;

    public OnlineMatchState(MatchStart start, String selfId) {
        if (start == null || !start.playerIds.contains(selfId)) {
            throw new IllegalArgumentException("本机身份不属于本局");
        }
        this.start = start;
        this.selfId = selfId;
        this.opponentId = start.playerIds.get(0).equals(selfId)
                ? start.playerIds.get(1) : start.playerIds.get(0);
    }

    public LocalUpdate recordLocal(int score, boolean ended) {
        if (score < 0) throw new IllegalArgumentException("得分不能为负");
        if (aborted || result != null || localEnded || score < localScore
                || (localPublished && score == localScore && !ended)) {
            return null;
        }
        localPublished = true;
        localScore = score;
        localEnded = ended;
        return new LocalUpdate(score, ended, ++localSeq);
    }

    public boolean recordOpponent(String matchId, String playerId,
                                  int score, long seq, boolean ended) {
        if (aborted || result != null || !start.matchId.equals(matchId)
                || !opponentId.equals(playerId) || score < 0 || seq < 0
                || seq <= opponentSeq || score < opponentScore || opponentEnded) {
            return false;
        }
        opponentScore = score;
        opponentSeq = seq;
        opponentEnded = ended;
        return true;
    }

    public boolean acceptResult(MatchResult next) {
        if (aborted || result != null || next == null || !localEnded
                || !start.matchId.equals(next.matchId)
                || next.scores.size() != 2
                || !next.scores.containsKey(selfId) || !next.scores.containsKey(opponentId)
                || next.scores.get(selfId) != localScore
                || next.scores.get(opponentId) < opponentScore
                || (opponentEnded && next.scores.get(opponentId) != opponentScore)) {
            return false;
        }
        // RESULT is authoritative even if a separate OPPONENT_OVER was not sent first.
        result = next;
        opponentScore = next.scores.get(opponentId);
        opponentEnded = true;
        return true;
    }

    public void abort() { if (result == null) aborted = true; }
    public int localScore() { return localScore; }
    public int opponentScore() { return opponentScore; }
    public boolean opponentKnown() { return opponentSeq >= 0 || result != null; }
    public boolean localEnded() { return localEnded; }
    public boolean opponentEnded() { return opponentEnded; }
    public boolean aborted() { return aborted; }
    public MatchResult result() { return result; }
}
