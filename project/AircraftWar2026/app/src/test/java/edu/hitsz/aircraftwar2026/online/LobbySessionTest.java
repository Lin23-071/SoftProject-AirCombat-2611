package edu.hitsz.aircraftwar2026.online;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import edu.hitsz.aircraftwar2026.network.RoomState;
import edu.hitsz.aircraftwar2026.network.MatchStart;

import static org.junit.Assert.*;

public class LobbySessionTest {
    private RoomState room(String code, String self, String difficulty, boolean ready) {
        return new RoomState(code, self, difficulty, Arrays.asList(
                new RoomState.Member(self, ready)));
    }

    private LobbySession joined() {
        LobbySession session = new LobbySession();
        session.connect();
        session.beginRoomRequest("join-1");
        assertTrue(session.applyRoomState(room("A", "self", "normal", false), "join-1"));
        return session;
    }

    private LobbySession joinedWithPeer() {
        LobbySession session = joined();
        assertTrue(session.applyRoomState(new RoomState("A", "self", "normal", Arrays.asList(
                new RoomState.Member("self", false), new RoomState.Member("peer", false))), ""));
        return session;
    }

    @Test public void disconnectedCannotSendRoomActions() {
        LobbySession session = new LobbySession();
        assertFalse(session.canRequestRoom());
        assertFalse(session.canReady());
    }

    @Test public void pendingJoinPreventsDuplicateRequestsAndReady() {
        LobbySession session = new LobbySession();
        session.connect();
        assertTrue(session.canRequestRoom());
        session.beginRoomRequest("join-1");
        assertFalse(session.canRequestRoom());
        assertFalse(session.canReady());
        assertNull(session.getRoom());
    }

    @Test public void unsolicitedOrWrongRequestCannotJoinRoom() {
        LobbySession session = new LobbySession();
        session.connect();
        RoomState snapshot = room("A", "self", "normal", false);
        assertFalse(session.applyRoomState(snapshot, "old-request"));
        session.beginRoomRequest("join-1");
        assertFalse(session.applyRoomState(snapshot, "old-request"));
        assertFalse(session.applyRoomState(snapshot, ""));
        assertNull(session.getRoom());
        assertTrue(session.matchesPending("join-1"));
    }

    @Test public void secondMemberEnablesReadyAndLocksRoomActions() {
        LobbySession session = joined();
        assertFalse(session.canRequestRoom());
        assertFalse(session.canReady());
        assertTrue(session.applyRoomState(new RoomState("A", "self", "normal", Arrays.asList(
                new RoomState.Member("self", false), new RoomState.Member("peer", false))), ""));
        assertTrue(session.canReady());
        assertFalse(session.hasPendingRequest());
    }

    @Test(expected = IllegalStateException.class)
    public void aloneCannotBeginReadyRequest() {
        joined().beginReadyRequest("ready-alone");
    }

    @Test public void readyDoesNotBecomeTrueUntilServerConfirms() {
        LobbySession session = joinedWithPeer();
        session.beginReadyRequest("ready-1");
        assertFalse(session.getRoom().isSelfReady());
        assertFalse(session.canReady());
        assertTrue(session.applyRoomState(room("A", "self", "normal", true), "ready-1"));
        assertTrue(session.getRoom().isSelfReady());
        assertFalse(session.canReady());
        assertFalse(session.hasPendingRequest());
    }

    @Test public void memberBroadcastDoesNotAcknowledgePendingReady() {
        LobbySession session = joinedWithPeer();
        session.beginReadyRequest("ready-1");
        RoomState update = new RoomState("A", "self", "normal", Arrays.asList(
                new RoomState.Member("self", false), new RoomState.Member("peer", true)));
        assertTrue(session.applyRoomState(update, ""));
        assertEquals(2, session.getRoom().members.size());
        assertTrue(session.matchesPending("ready-1"));
    }

    @Test public void serverConfirmedReadyBroadcastAlsoAcknowledgesReady() {
        LobbySession session = joinedWithPeer();
        session.beginReadyRequest("ready-1");
        assertTrue(session.applyRoomState(room("A", "self", "normal", true), ""));
        assertFalse(session.hasPendingRequest());
        assertTrue(session.getRoom().isSelfReady());
    }

    @Test public void wrongErrorDoesNotUnlockPendingRequest() {
        LobbySession session = joinedWithPeer();
        session.beginReadyRequest("ready-1");
        assertFalse(session.rejectRequest("old-request"));
        assertTrue(session.matchesPending("ready-1"));
        assertTrue(session.rejectRequest("ready-1"));
        assertTrue(session.canReady());
    }

    @Test public void joinErrorPermitsAnotherRoomRequest() {
        LobbySession session = new LobbySession();
        session.connect();
        session.beginRoomRequest("join-1");
        assertTrue(session.rejectRequest("join-1"));
        assertTrue(session.canRequestRoom());
        assertNull(session.getRoom());
    }

    @Test public void otherRoomPlayerOrDifficultyCannotReplaceCurrentRoom() {
        LobbySession session = joined();
        assertFalse(session.applyRoomState(room("B", "self", "normal", false), ""));
        assertFalse(session.applyRoomState(room("A", "other", "normal", false), ""));
        assertFalse(session.applyRoomState(room("A", "self", "hard", false), ""));
        assertEquals("A", session.getRoom().roomCode);
    }

    @Test public void disconnectClearsRoomAndPendingRequest() {
        LobbySession session = joinedWithPeer();
        session.beginReadyRequest("ready-1");
        session.disconnect();
        assertNull(session.getRoom());
        assertFalse(session.hasPendingRequest());
        assertFalse(session.canReady());
        assertFalse(session.applyRoomState(room("A", "self", "normal", true), "ready-1"));
        session.connect();
        assertTrue(session.canRequestRoom());
        assertFalse(session.applyRoomState(room("A", "self", "normal", true), "ready-1"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void duplicateMembersAreInvalid() {
        new RoomState("A", "self", "normal", Arrays.asList(
                new RoomState.Member("self", false), new RoomState.Member("self", true)));
    }

    @Test public void snapshotDefensivelyCopiesMembers() {
        List<RoomState.Member> members = new ArrayList<>();
        members.add(new RoomState.Member("self", false));
        RoomState snapshot = new RoomState("A", "self", "normal", members);
        members.clear();
        assertEquals(1, snapshot.members.size());
    }

    private MatchStart match(String id, String code, String difficulty, String self) {
        return new MatchStart(id, code, difficulty, Arrays.asList(self, "peer"));
    }

    @Test public void startRequiresAConnectedConfirmedRoom() {
        LobbySession session = new LobbySession();
        MatchStart start = match("m1", "A", "normal", "self");
        assertFalse(session.startMatch(start));
        session.connect();
        session.beginRoomRequest("join-1");
        assertFalse(session.startMatch(start));
    }

    @Test public void startValidatesRoomDifficultyAndSelfIdentity() {
        LobbySession session = joined();
        assertFalse(session.startMatch(match("m1", "B", "normal", "self")));
        assertFalse(session.startMatch(match("m1", "A", "hard", "self")));
        assertFalse(session.startMatch(match("m1", "A", "normal", "other")));
        assertNull(session.getMatch());
    }

    @Test public void startCannotReplaceAKnownOpponent() {
        LobbySession session = joined();
        session.applyRoomState(new RoomState("A", "self", "normal", Arrays.asList(
                new RoomState.Member("self", true), new RoomState.Member("known", true))), "");
        assertFalse(session.startMatch(match("m1", "A", "normal", "self")));
    }

    @Test public void authoritativeStartCompletesPendingReadyAndLocksLobby() {
        LobbySession session = joinedWithPeer();
        session.beginReadyRequest("ready-1");
        assertTrue(session.startMatch(match("m1", "A", "normal", "self")));
        assertFalse(session.hasPendingRequest());
        assertFalse(session.canReady());
        assertFalse(session.canRequestRoom());
        assertEquals("m1", session.getMatch().matchId);
    }

    @Test public void repeatedStartOrRoomBroadcastCannotResetActiveGame() {
        LobbySession session = joined();
        assertTrue(session.startMatch(match("m1", "A", "normal", "self")));
        assertFalse(session.startMatch(match("m1", "A", "normal", "self")));
        assertFalse(session.startMatch(match("m2", "A", "normal", "self")));
        assertFalse(session.applyRoomState(room("A", "self", "normal", false), ""));
        assertEquals("m1", session.getMatch().matchId);
    }

    @Test public void disconnectDropsActiveMatchAndRejectsLateStart() {
        LobbySession session = joined();
        MatchStart start = match("m1", "A", "normal", "self");
        assertTrue(session.startMatch(start));
        session.disconnect();
        assertNull(session.getMatch());
        assertFalse(session.startMatch(start));
    }

    @Test(expected = IllegalArgumentException.class)
    public void startRejectsDuplicatePlayerIds() {
        new MatchStart("m1", "A", "normal", Arrays.asList("self", "self"));
    }

    @Test public void startSnapshotCopiesPlayerIds() {
        List<String> ids = new ArrayList<>(Arrays.asList("self", "peer"));
        MatchStart start = new MatchStart("m1", "A", "normal", ids);
        ids.clear();
        assertEquals(2, start.playerIds.size());
    }

    @Test public void lobbyAbortMustMatchRoomAndCannotReferToOldMatch() {
        LobbySession session = joined();
        assertTrue(session.acceptsAbort("A", ""));
        assertFalse(session.acceptsAbort("B", ""));
        assertFalse(session.acceptsAbort("A", "old-match"));
    }

    @Test public void activeAbortMustMatchCurrentMatchAndRoom() {
        LobbySession session = joined();
        session.startMatch(match("m1", "A", "normal", "self"));
        assertTrue(session.acceptsAbort("A", "m1"));
        assertFalse(session.acceptsAbort("A", ""));
        assertFalse(session.acceptsAbort("A", "old-match"));
        assertFalse(session.acceptsAbort("B", "m1"));
        session.disconnect();
        assertFalse(session.acceptsAbort("A", "m1"));
    }
}
