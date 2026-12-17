package edu.hitsz.aircraftwar2026.network;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** Immutable START information; room identity is checked by LobbySession. */
public final class MatchStart {
    public final String matchId;
    public final String roomCode;
    public final String difficulty;
    public final List<String> playerIds;

    public MatchStart(String matchId, String roomCode, String difficulty, List<String> playerIds) {
        if (matchId == null || matchId.trim().isEmpty()
                || roomCode == null || roomCode.trim().isEmpty()) {
            throw new IllegalArgumentException("对局和房间编号不能为空");
        }
        if (!"easy".equals(difficulty) && !"normal".equals(difficulty)
                && !"hard".equals(difficulty)) {
            throw new IllegalArgumentException("无效难度");
        }
        if (playerIds == null || playerIds.size() != 2
                || new HashSet<>(playerIds).size() != 2) {
            throw new IllegalArgumentException("START 必须包含两名不同玩家");
        }
        for (String id : playerIds) {
            if (id == null || id.trim().isEmpty()) {
                throw new IllegalArgumentException("玩家编号不能为空");
            }
        }
        this.matchId = matchId;
        this.roomCode = roomCode;
        this.difficulty = difficulty;
        this.playerIds = Collections.unmodifiableList(new ArrayList<>(playerIds));
    }
}
