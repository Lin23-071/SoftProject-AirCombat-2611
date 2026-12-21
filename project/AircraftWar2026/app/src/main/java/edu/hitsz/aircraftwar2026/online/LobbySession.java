package edu.hitsz.aircraftwar2026.online;

import edu.hitsz.aircraftwar2026.network.RoomState;
import edu.hitsz.aircraftwar2026.network.MatchStart;

/** Main-thread-owned lobby state; does not access Android views or sockets. */
// 职责：主线程持有的大厅状态：管理连接、待确认请求、房间快照和开局。只有与当前请求及房间身份匹配的服务端消息才能推进状态，不把发出请求直接当成功。
public final class LobbySession {
    private boolean connected;
    private RoomState room;
    private MatchStart match;
    // 当前唯一等待确认的房间操作；服务端回 request_id 后才清空。
    private String pendingRequestId;
    // 区分首份入房确认与房内准备确认：首份房间必须精确关联建房或入房请求。
    private boolean waitingForRoom;

    // 先清掉旧会话，再进入已连接但尚未加入房间的状态。
    public void connect() {
        disconnect();
        connected = true;
    }

    // 清空连接、房间、对局和未确认请求，后续必须重新建连。
    public void disconnect() {
        connected = false;
        room = null;
        match = null;
        clearPending();
    }

    // 读取会话是否处于已连接状态，供按钮和心跳判断。
    public boolean isConnected() {
        return connected;
    }

    // 读取最近一份已确认的房间快照；没有加入房间时为 null。
    public RoomState getRoom() {
        return room;
    }

    // 读取已经确认的开局数据；尚未开局时为 null。
    public MatchStart getMatch() {
        return match;
    }

    // 校验中断消息属于当前房间；已开局时还必须匹配本局 match_id。
    public boolean acceptsAbort(String roomCode, String matchId) {
        if (!connected || room == null || !room.roomCode.equals(roomCode)) {
            return false;
        }
        return match == null ? matchId == null || matchId.isEmpty()
                : match.matchId.equals(matchId);
    }

    // 验证连接、房间、难度与双方身份后只接受一次 START，并清掉待确认操作。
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

    // 只有连接成功、未入房、未开局且无待确认请求时才能建房或入房。
    public boolean canRequestRoom() {
        return connected && match == null && room == null && pendingRequestId == null;
    }

    // 两名玩家都已进入房间后，才允许自己点击准备；与服务端的准备条件一致。
    public boolean canReady() {
        return connected && match == null && room != null
                && room.members.size() == 2 && !room.isSelfReady() && pendingRequestId == null;
    }

    // 记录建房或入房请求编号，进入等待首份房间确认的状态。
    public void beginRoomRequest(String requestId) {
        if (!canRequestRoom()) {
            throw new IllegalStateException("当前不能创建或加入房间");
        }
        begin(requestId, true);
    }

    // 记录准备请求编号；发出请求不等于服务端已确认准备。
    public void beginReadyRequest(String requestId) {
        if (!canReady()) {
            throw new IllegalStateException("当前不能准备");
        }
        begin(requestId, false);
    }

    // 首份房间状态必须匹配建房或入房编号；后续快照必须保持房间、自己身份和难度一致。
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

    // 只处理当前等待请求的 ERROR，释放等待状态，旧请求错误不改变新状态。
    public boolean rejectRequest(String requestId) {
        if (!matchesPending(requestId)) {
            return false;
        }
        clearPending();
        return true;
    }

    // 按 request_id 判断响应是否对应当前等待的操作。
    public boolean matchesPending(String requestId) {
        return pendingRequestId != null && pendingRequestId.equals(requestId);
    }

    // 读取是否还有服务端未确认的请求，用于禁止重复点击和取消计时。
    public boolean hasPendingRequest() {
        return pendingRequestId != null;
    }

    // 校验并保存请求编号，同时区分等待入房与等待准备。
    private void begin(String requestId, boolean waitingForRoom) {
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("请求编号不能为空");
        }
        pendingRequestId = requestId;
        this.waitingForRoom = waitingForRoom;
    }

    // 清空待确认请求标记，允许下一次符合状态的操作。
    private void clearPending() {
        pendingRequestId = null;
        waitingForRoom = false;
    }
}
