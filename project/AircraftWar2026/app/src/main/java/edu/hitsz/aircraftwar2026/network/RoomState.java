package edu.hitsz.aircraftwar2026.network;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Immutable server-confirmed room snapshot. */
public final class RoomState {
    public static final class Member {
        public final String playerId;
        public final boolean ready;

        public Member(String playerId, boolean ready) {
            requireText(playerId);
            this.playerId = playerId;
            this.ready = ready;
        }
    }

    public final String roomCode;
    public final String playerId;
    public final String difficulty;
    public final List<Member> members;

    public RoomState(String roomCode, String playerId, String difficulty, List<Member> members) {
        requireText(roomCode);
        requireText(playerId);
        if (!"easy".equals(difficulty) && !"normal".equals(difficulty)
                && !"hard".equals(difficulty)) {
            throw new IllegalArgumentException("无效难度");
        }
        if (members == null || members.isEmpty() || members.size() > 2) {
            throw new IllegalArgumentException("房间成员必须为一到两人");
        }
        Set<String> ids = new HashSet<>();
        for (Member member : members) {
            if (member == null || !ids.add(member.playerId)) {
                throw new IllegalArgumentException("成员为空或重复");
            }
        }
        if (!ids.contains(playerId)) {
            throw new IllegalArgumentException("房间缺少本机玩家");
        }
        this.roomCode = roomCode;
        this.playerId = playerId;
        this.difficulty = difficulty;
        this.members = Collections.unmodifiableList(new ArrayList<>(members));
    }

    public boolean isSelfReady() {
        for (Member member : members) {
            if (playerId.equals(member.playerId)) {
                return member.ready;
            }
        }
        return false;
    }

    private static void requireText(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("标识不能为空");
        }
    }
}
