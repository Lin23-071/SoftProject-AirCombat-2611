package edu.hitsz.aircraftwar2026.online;

import edu.hitsz.aircraftwar2026.network.MatchStart;
import edu.hitsz.aircraftwar2026.network.MatchResult;

/** Main-thread-owned score and ending rules, independently testable without Android. */
// 职责：主线程内的对局状态：分开管理本机与对手分数、消息序号和结束锁分。先死亡的一方等待；只有与本局身份和已确认分数一致的 RESULT 才能进入结果页。
public final class OnlineMatchState {
    // 职责：一次待发送的本机值快照，只包含分数、结束标记和序号，避免跨线程共享游戏对象。
    public static final class LocalUpdate {
        public final int score;
        public final boolean ended;
        public final long seq;

        // 固定本次上报的分数、结束标记和序号。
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
    // 本机 SCORE 与 GAME_OVER 共用一个递增序号，死亡消息不另开一套序号。
    private long localSeq;
    // -1 表示对手数据还未知；0 分消息本身是合法数据，不能拿分数 0 代表未知。
    private long opponentSeq = -1;
    // 保证初始 0 分也可发送一次；后续相同分数仅在结束标记变化时发送。
    private boolean localPublished;
    // 双方结束独立：一方死亡锁分并等待，另一方可以继续游戏。
    private boolean localEnded;
    private boolean opponentEnded;
    private boolean aborted;
    private MatchResult result;

    // 管理本局对战状态
    public OnlineMatchState(MatchStart start, String selfId) {
        if (start == null || !start.playerIds.contains(selfId)) {
            throw new IllegalArgumentException("本机身份不属于本局");
        }
        this.start = start;
        this.selfId = selfId;
        this.opponentId = start.playerIds.get(0).equals(selfId)
                ? start.playerIds.get(1) : start.playerIds.get(0);
    }

    // 接收本机的新分数和死亡状态，如果是有效更新，就保存最新状态，并生成新的 seq 序号，交给外部发送，SCORE 与 GAME_OVER 共用递增序号。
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

    // 接收服务器转发的对手得分。检查是否属于当前对局、是否来自正确的玩家、是否是有效的新消息，然后更新对手得分。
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

    // 接收服务器最终结算结果，核对对局 ID、双方玩家身份、最终得分等信息，确认结果有效后保存。
    public boolean acceptResult(MatchResult next) {
        // RESULT 不能修改本机已上报的最终分；已确认死亡的对手也不能再次改变分数。
        if (aborted || result != null || next == null || !localEnded
                || !start.matchId.equals(next.matchId)
                || next.scores.size() != 2
                || !next.scores.containsKey(selfId) || !next.scores.containsKey(opponentId)
                || next.scores.get(selfId) != localScore
                || next.scores.get(opponentId) < opponentScore
                || (opponentEnded && next.scores.get(opponentId) != opponentScore)) {
            return false;
        }
        // RESULT 是权威结束确认：即使独立的 OPPONENT_OVER 尚未先到，也可确认对手已结束。
        result = next;
        opponentScore = next.scores.get(opponentId);
        opponentEnded = true;
        return true;
    }

    // 没有正常结果时把本局标记为中断，后续比分和结果不再接受。
    public void abort() { if (result == null) aborted = true; }
    // 读取本机当前或已经锁定的最终分数。
    public int localScore() { return localScore; }
    // 读取目前已确认的对手分数。
    public int opponentScore() { return opponentScore; }
    // 区分尚未收到对手数据与对手确实为 0 分。
    public boolean opponentKnown() { return opponentSeq >= 0 || result != null; }
    // 读取本机是否已结束，用来决定等待与停止游戏。
    public boolean localEnded() { return localEnded; }
    // 读取对手是否已结束，本机未结束时仍可继续。
    public boolean opponentEnded() { return opponentEnded; }
    // 读取对局是否异常中断。
    public boolean aborted() { return aborted; }
    // 读取已接受的服务端最终结果；尚未确认时为 null。
    public MatchResult result() { return result; }
}
