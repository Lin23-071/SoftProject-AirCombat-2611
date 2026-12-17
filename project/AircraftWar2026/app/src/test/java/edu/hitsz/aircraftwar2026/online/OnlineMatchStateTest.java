package edu.hitsz.aircraftwar2026.online;

import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import edu.hitsz.aircraftwar2026.network.MatchResult;
import edu.hitsz.aircraftwar2026.network.MatchStart;

import static org.junit.Assert.*;

public class OnlineMatchStateTest {
    private OnlineMatchState state() {
        return new OnlineMatchState(new MatchStart("match1", "room1", "normal",
                Arrays.asList("self", "peer")), "self");
    }

    private MatchResult result(String matchId, int own, int peer) {
        Map<String, Integer> scores = new LinkedHashMap<>();
        scores.put("self", own);
        scores.put("peer", peer);
        return new MatchResult(matchId, scores, own == peer ? null : own > peer ? "self" : "peer");
    }

    @Test public void zeroScoreIsPublishedOnceAndUnchangedFramesAreSkipped() {
        OnlineMatchState state = state();
        OnlineMatchState.LocalUpdate first = state.recordLocal(0, false);
        assertEquals(1, first.seq);
        assertFalse(first.ended);
        assertNull(state.recordLocal(0, false));
        assertEquals(2, state.recordLocal(10, false).seq);
    }

    @Test public void deathWithSameScoreIsStillPublishedExactlyOnce() {
        OnlineMatchState state = state();
        state.recordLocal(20, false);
        OnlineMatchState.LocalUpdate ended = state.recordLocal(20, true);
        assertTrue(ended.ended);
        assertEquals(2, ended.seq);
        assertNull(state.recordLocal(20, true));
        assertNull(state.recordLocal(30, false));
        assertEquals(20, state.localScore());
    }

    @Test public void scoreIncreaseOnDeathIsIncludedInFinalSnapshot() {
        OnlineMatchState state = state();
        state.recordLocal(10, false);
        OnlineMatchState.LocalUpdate ended = state.recordLocal(50, true);
        assertEquals(50, ended.score);
        assertTrue(state.localEnded());
    }

    @Test public void decreasingLocalScoreIsNotPublished() {
        OnlineMatchState state = state();
        state.recordLocal(30, false);
        assertNull(state.recordLocal(20, false));
        assertEquals(30, state.localScore());
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeLocalScoreIsInvalid() { state().recordLocal(-1, false); }

    @Test public void opponentUpdateRequiresCurrentMatchAndOpponentIdentity() {
        OnlineMatchState state = state();
        assertFalse(state.recordOpponent("old", "peer", 10, 1, false));
        assertFalse(state.recordOpponent("match1", "self", 10, 1, false));
        assertFalse(state.opponentKnown());
        assertTrue(state.recordOpponent("match1", "peer", 0, 1, false));
        assertTrue(state.opponentKnown());
    }

    @Test public void duplicateOutOfOrderOrDecreasingOpponentScoresAreIgnored() {
        OnlineMatchState state = state();
        assertTrue(state.recordOpponent("match1", "peer", 30, 2, false));
        assertFalse(state.recordOpponent("match1", "peer", 40, 2, false));
        assertFalse(state.recordOpponent("match1", "peer", 40, 1, false));
        assertFalse(state.recordOpponent("match1", "peer", 20, 3, false));
        assertEquals(30, state.opponentScore());
    }

    @Test public void invalidOpponentNumbersDoNotAlterState() {
        OnlineMatchState state = state();
        assertFalse(state.recordOpponent("match1", "peer", -1, 1, false));
        assertFalse(state.recordOpponent("match1", "peer", 1, -1, false));
        assertFalse(state.opponentKnown());
    }

    @Test public void opponentDeathLocksTheirScoreButLocalGameContinues() {
        OnlineMatchState state = state();
        assertTrue(state.recordOpponent("match1", "peer", 40, 1, true));
        assertFalse(state.recordOpponent("match1", "peer", 50, 2, false));
        assertNotNull(state.recordLocal(100, false));
        assertFalse(state.localEnded());
        assertEquals(40, state.opponentScore());
    }

    @Test public void localDeathKeepsAcceptingOpponentScoresAndDoesNotCreateResult() {
        OnlineMatchState state = state();
        state.recordLocal(20, true);
        assertTrue(state.recordOpponent("match1", "peer", 50, 1, false));
        assertTrue(state.recordOpponent("match1", "peer", 70, 2, false));
        assertNull(state.result());
        assertTrue(state.localEnded());
    }

    @Test public void resultBeforeLocalDeathIsRejected() {
        OnlineMatchState state = state();
        state.recordLocal(20, false);
        assertFalse(state.acceptResult(result("match1", 20, 10)));
        assertNull(state.result());
    }

    @Test public void resultMustMatchCurrentMatchAndLockedLocalScore() {
        OnlineMatchState state = state();
        state.recordLocal(20, true);
        assertFalse(state.acceptResult(result("old", 20, 10)));
        assertFalse(state.acceptResult(result("match1", 30, 10)));
        assertFalse(state.acceptResult(result("match1", 10, 10)));
    }

    @Test public void resultCannotSubstituteAnotherPlayer() {
        OnlineMatchState state = state();
        state.recordLocal(20, true);
        Map<String, Integer> scores = new LinkedHashMap<>();
        scores.put("self", 20);
        scores.put("other", 10);
        assertFalse(state.acceptResult(new MatchResult("match1", scores, "self")));
    }

    @Test public void resultCannotReduceOrChangeLockedOpponentScore() {
        OnlineMatchState state = state();
        state.recordLocal(20, true);
        state.recordOpponent("match1", "peer", 40, 1, false);
        assertFalse(state.acceptResult(result("match1", 20, 30)));
        state.recordOpponent("match1", "peer", 40, 2, true);
        assertFalse(state.acceptResult(result("match1", 20, 50)));
    }

    @Test public void resultCanConfirmOpponentDeathWithoutSeparateOverMessage() {
        OnlineMatchState state = state();
        state.recordLocal(20, true);
        assertTrue(state.acceptResult(result("match1", 20, 40)));
        assertEquals("peer", state.result().winnerId);
        assertTrue(state.opponentEnded());
        assertTrue(state.opponentKnown());
        assertEquals(40, state.opponentScore());
    }

    @Test public void acceptedResultCannotBeReopenedOrMutatedByLaterMessages() {
        OnlineMatchState state = state();
        state.recordLocal(20, true);
        assertTrue(state.acceptResult(result("match1", 20, 10)));
        assertFalse(state.acceptResult(result("match1", 20, 50)));
        assertFalse(state.recordOpponent("match1", "peer", 50, 99, true));
        assertNull(state.recordLocal(100, true));
        assertEquals(10, state.result().scores.get("peer").intValue());
    }

    @Test public void equalScoresAreADraw() {
        OnlineMatchState state = state();
        state.recordLocal(0, true);
        assertTrue(state.acceptResult(result("match1", 0, 0)));
        assertNull(state.result().winnerId);
    }

    @Test public void abortBlocksAllFurtherScoresAndNormalResult() {
        OnlineMatchState state = state();
        state.recordLocal(20, true);
        state.abort();
        assertTrue(state.aborted());
        assertNull(state.recordLocal(40, false));
        assertFalse(state.recordOpponent("match1", "peer", 10, 1, true));
        assertFalse(state.acceptResult(result("match1", 20, 10)));
    }

    @Test public void completedMatchIsNotChangedToAborted() {
        OnlineMatchState state = state();
        state.recordLocal(20, true);
        state.acceptResult(result("match1", 20, 10));
        state.abort();
        assertFalse(state.aborted());
    }

    @Test(expected = IllegalArgumentException.class)
    public void inconsistentWinnerIsInvalid() {
        Map<String, Integer> scores = new LinkedHashMap<>();
        scores.put("self", 20);
        scores.put("peer", 10);
        new MatchResult("match1", scores, "peer");
    }

    @Test(expected = IllegalArgumentException.class)
    public void drawCannotNameAWinner() {
        Map<String, Integer> scores = new LinkedHashMap<>();
        scores.put("self", 20);
        scores.put("peer", 20);
        new MatchResult("match1", scores, "self");
    }

    @Test public void resultDefensivelyCopiesScoreMap() {
        Map<String, Integer> scores = new LinkedHashMap<>();
        scores.put("self", 20);
        scores.put("peer", 10);
        MatchResult result = new MatchResult("match1", scores, "self");
        scores.put("peer", 100);
        assertEquals(10, result.scores.get("peer").intValue());
    }
}
