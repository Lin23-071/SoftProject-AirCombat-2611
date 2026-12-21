package edu.hitsz.aircraftwar2026.network;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Immutable server-confirmed room snapshot. */
// 职责：服务端房间快照：包含房间号、接收者自己的玩家 ID、难度与成员准备状态。构造时验证成员和身份，拷贝成只读列表。
public final class RoomState {
    // 职责：单个房间成员的身份与准备状态，来自服务端确认。
    public static final class Member {
        public final String playerId;
        public final boolean ready;

        // 创建一名成员的身份与服务端准备状态。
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

    // 校验房间、难度和一至两名不同成员，必须包含接收者自己，再防御性拷贝为只读快照。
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

    // 按本机 playerId 查找成员，读取服务端确认的准备状态。
    public boolean isSelfReady() {
        for (Member member : members) {
            if (playerId.equals(member.playerId)) {
                return member.ready;
            }
        }
        return false;
    }

    // 验证身份和房间等必要字符串不为空。
    private static void requireText(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("标识不能为空");
        }
    }
}
