package edu.hitsz.aircraftwar2026.online;

import edu.hitsz.aircraftwar2026.network.RoomState;
import edu.hitsz.aircraftwar2026.network.MatchStart;

/** Main-thread-owned lobby state; does not access Android views or sockets. */
public final class LobbySession {
    private boolean connected;
    private RoomState room;
    private MatchStart match;
    private String pendingRequestId;
    private boolean waitingForRoom;

    public void connect() {
        disconnect();
        connected = true;
    }

    public void disconnect() {
        connected = false;
        room = null;
        match = null;
        clearPending();
    }

    public boolean isConnected() {
        return connected;
    }

    public RoomState getRoom() {
        return room;
    }

    public MatchStart getMatch() {
        return match;
    }

    public boolean acceptsAbort(String roomCode, String matchId) {
        if (!connected || room == null || !room.roomCode.equals(roomCode)) {
            return false;
        }
        return match == null ? matchId == null || matchId.isEmpty()
                : match.matchId.equals(matchId);
    }

    public boolean startMatch(MatchStart next) {
        if (!connected || room == null || match != null || next == null
                || !room.roomCode.equals(next.roomCode)
                || !room.difficulty.equals(next.difficulty)
                || !next.playerIds.contains(room.playerId)) {
            return false;
        }
        for (RoomState.Member member : room.members) {
            if (!next.playerIds.contains(member.playerId)) {
                return false;
            }
        }
        // START is the server's authoritative confirmation that both are ready,
        // including when it arrives before a separate READY acknowledgement.
        match = next;
        clearPending();
        return true;
    }

    public boolean canRequestRoom() {
        return connected && match == null && room == null && pendingRequestId == null;
    }

    public boolean canReady() {
        return connected && match == null && room != null
                && !room.isSelfReady() && pendingRequestId == null;
    }

    public void beginRoomRequest(String requestId) {
        if (!canRequestRoom()) {
            throw new IllegalStateException("当前不能创建或加入房间");
        }
        begin(requestId, true);
    }

    public void beginReadyRequest(String requestId) {
        if (!canReady()) {
            throw new IllegalStateException("当前不能准备");
        }
        begin(requestId, false);
    }

    public boolean applyRoomState(RoomState next, String requestId) {
        if (!connected || match != null || next == null) {
            return false;
        }
        if (room == null) {
            if (!waitingForRoom || !matchesPending(requestId)) {
                return false;
            }
        } else if (!room.roomCode.equals(next.roomCode)
                || !room.playerId.equals(next.playerId)
                || !room.difficulty.equals(next.difficulty)) {
            return false;
        }
        room = next;
        if (waitingForRoom || matchesPending(requestId) || next.isSelfReady()) {
            clearPending();
        }
        return true;
    }

    public boolean rejectRequest(String requestId) {
        if (!matchesPending(requestId)) {
            return false;
        }
        clearPending();
        return true;
    }

    public boolean matchesPending(String requestId) {
        return pendingRequestId != null && pendingRequestId.equals(requestId);
    }

    public boolean hasPendingRequest() {
        return pendingRequestId != null;
    }

    private void begin(String requestId, boolean waitingForRoom) {
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("请求编号不能为空");
        }
        pendingRequestId = requestId;
        this.waitingForRoom = waitingForRoom;
    }

    private void clearPending() {
        pendingRequestId = null;
        waitingForRoom = false;
    }
}
