package edu.hitsz.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** B1: TCP lobby/match server. UTF-8, one JSON object per line, newline flushed. */
public final class MatchServer {
    public static final long HEARTBEAT_TIMEOUT_MILLIS = 15_000;

    private final Map<String, Room> rooms = new LinkedHashMap<>();
    private final Map<Session, Room> sessionRooms = new LinkedHashMap<>();
    private final List<Session> sessions = new ArrayList<>();
    // 另外记录实际 socket，确保刚接入、主动离房等阶段的连接也能随服务停止。
    private final List<Socket> clientSockets = new ArrayList<>();
    private final SecureRandom random = new SecureRandom();
    private volatile boolean running = true;
    private ServerSocket serverSocket;
    private ScheduledExecutorService watchdog;

    /** Line-oriented protocol entry point; also used directly by the self-test. */
    public synchronized void onLine(Session session, String line) {
        if (!running || session.isClosed()) {
            return;
        }
        session.touch();
        if (!sessions.contains(session)) {
            sessions.add(session);
        }
        Map<String, Object> packet;
        Map<String, Object> payload;
        String type;
        String requestId;
        try {
            packet = Json.object(Json.parse(line));
            type = Json.text(packet, "type");
            Object rawPayload = packet.get("payload");
            payload = rawPayload instanceof Map ? Json.object(rawPayload) : Json.map();
            Object rawRequestId = packet.get("request_id");
            requestId = rawRequestId instanceof String ? (String) rawRequestId : "";
        } catch (IllegalArgumentException error) {
            session.send(Packets.error("", "BAD_PACKET", "报文不是合法 JSON 或缺少 type"));
            return;
        }

        try {
            switch (type) {
                case "PING":
                    session.send(Packets.pong(requestId, Json.map()));
                    break;
                case "PONG":
                    break;
                case "CREATE_ROOM":
                    createRoom(session, payload, requestId);
                    break;
                case "JOIN_ROOM":
                    joinRoom(session, payload, requestId);
                    break;
                case "READY":
                    ready(session, packet, requestId);
                    break;
                case "SCORE":
                case "GAME_OVER":
                    publishScore(session, packet, payload, requestId, "GAME_OVER".equals(type));
                    break;
                case "LEAVE":
                    disconnect(session, "玩家主动离开");
                    break;
                default:
                    session.send(Packets.error(requestId, "UNSUPPORTED", "不支持的消息：" + type));
            }
        } catch (IllegalArgumentException error) {
            session.send(Packets.error(requestId, "BAD_REQUEST", error.getMessage()));
        }
    }

    private void createRoom(Session session, Map<String, Object> payload, String requestId) {
        if (sessionRooms.containsKey(session)) {
            throw new IllegalArgumentException("已在房间中，请先离开");
        }
        String difficulty = Json.text(payload, "difficulty");
        if (!RankRecord.isDifficulty(difficulty)) {
            throw new IllegalArgumentException("无效难度");
        }
        String roomCode = newRoomCode();
        Room room = new Room(roomCode, difficulty);
        rooms.put(roomCode, room);
        attach(room, session);
        session.send(Packets.roomState(room, session.playerId(), requestId));
    }

    private void joinRoom(Session session, Map<String, Object> payload, String requestId) {
        if (sessionRooms.containsKey(session)) {
            throw new IllegalArgumentException("已在房间中，请先离开");
        }
        String roomCode = Json.text(payload, "room_code");
        String difficulty = Json.text(payload, "difficulty");
        if (!RankRecord.isDifficulty(difficulty)) {
            throw new IllegalArgumentException("无效难度");
        }
        Room room = rooms.get(roomCode);
        if (room == null || room.phase == Room.Phase.SETTLED) {
            throw new IllegalArgumentException("房间不存在");
        }
        if (room.size() >= 2 || room.phase == Room.Phase.PLAYING) {
            throw new IllegalArgumentException("房间已满或已开局");
        }
        if (!room.difficulty.equals(difficulty)) {
            throw new IllegalArgumentException("难度与房间不符");
        }
        attach(room, session);
        for (Session member : room.allSessions()) {
            member.send(Packets.roomState(room, member.playerId(),
                    member == session ? requestId : null));
        }
    }

    private void attach(Room room, Session session) {
        String playerId;
        do {
            playerId = "p-" + UUID.randomUUID().toString().substring(0, 8);
        } while (room.has(playerId));
        room.add(session, playerId);
        sessionRooms.put(session, room);
    }

    private void ready(Session session, Map<String, Object> packet, String requestId) {
        Room room = sessionRooms.get(session);
        if (room == null || room.phase != Room.Phase.WAIT_READY) {
            throw new IllegalArgumentException("当前房间不能准备");
        }
        Object rawRoomCode = packet.get("room_code");
        if (!(rawRoomCode instanceof String) || !room.roomCode.equals(rawRoomCode)) {
            throw new IllegalArgumentException("房间码不匹配");
        }
        room.markReady(session.playerId());
        for (Session member : room.allSessions()) {
            member.send(Packets.roomState(room, member.playerId(), null));
        }
        if (room.bothReady()) {
            room.beginMatch("m-" + UUID.randomUUID().toString().substring(0, 8));
            for (Session member : room.allSessions()) {
                member.send(Packets.start(room));
            }
        }
    }

    private void publishScore(Session session, Map<String, Object> packet,
                              Map<String, Object> payload, String requestId, boolean ended) {
        Room room = sessionRooms.get(session);
        String matchId = Json.text(packet, "match_id");
        long seq = Json.integer(packet, "seq");
        long rawScore = Json.integer(payload, ended ? "final_score" : "score");
        if (seq < 0 || rawScore < 0 || rawScore > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("分数或序号超出范围");
        }
        if (room == null || room.phase != Room.Phase.PLAYING || !matchId.equals(room.matchId)) {
            session.send(Packets.error(requestId, "MATCH_MISMATCH", "对局不存在或已结束"));
            return;
        }
        String playerId = session.playerId();
        if (!room.acceptScore(playerId, (int) rawScore, seq, ended)) {
            return; // stale / decreasing score / already ended: ignore, never forward
        }
        String opponentType = ended ? "OPPONENT_OVER" : "OPPONENT_SCORE";
        for (Session other : room.others(playerId)) {
            other.send(Packets.opponent(opponentType, room, playerId, (int) rawScore, seq));
        }
        if (room.bothEnded() && !room.isResultSent()) {
            room.settle();
            for (Session member : room.allSessions()) {
                member.send(Packets.result(room));
            }
        }
    }

    public synchronized void onDisconnect(Session session) {
        session.markClosed();
        disconnect(session, "连接断开");
    }

    private synchronized void disconnect(Session session, String reason) {
        Room room = sessionRooms.remove(session);
        sessions.remove(session);
        if (room == null) {
            return;
        }
        rooms.remove(room.roomCode);
        for (Session other : room.others(session.playerId())) {
            other.send(Packets.abort(room, reason));
            sessionRooms.remove(other);
        }
    }

    public synchronized void startWatchdog(long timeoutMillis) {
        if (!running || watchdog != null) {
            return;
        }
        watchdog = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "match-heartbeat-watchdog");
            thread.setDaemon(true);
            return thread;
        });
        watchdog.scheduleAtFixedRate(() -> {
            long now = System.currentTimeMillis();
            List<Session> stale = new ArrayList<>();
            synchronized (MatchServer.this) {
                for (Session session : new ArrayList<>(sessions)) {
                    if (now - session.lastSeenMillis() >= timeoutMillis) {
                        stale.add(session);
                    }
                }
                for (Session session : stale) {
                    // 先停止接收该会话的新请求，再在锁外完成通知和关闭。
                    session.markClosed();
                    Room room = sessionRooms.get(session);
                    if (room != null) {
                        session.send(Packets.abort(room, "心跳超时"));
                    }
                    disconnect(session, "心跳超时");
                }
            }
            // 关闭连接放在房间锁之外，避免影响其他玩家处理消息。
            for (Session session : stale) {
                session.closeAfterSending();
            }
        }, 1000, 1000, TimeUnit.MILLISECONDS);
    }

    public synchronized void start(int port) throws IOException {
        if (!running || serverSocket != null) {
            throw new IllegalStateException("服务已经启动或已停止，请新建服务实例");
        }
        serverSocket = new ServerSocket(port);
        ServerSocket listener = serverSocket;
        Thread acceptor = new Thread(() -> {
            while (running) {
                try {
                    Socket socket = listener.accept();
                    boolean accepted;
                    synchronized (MatchServer.this) {
                        accepted = running;
                        if (accepted) {
                            clientSockets.add(socket);
                        }
                    }
                    if (!accepted) {
                        socket.close();
                        continue;
                    }
                    Thread worker = new Thread(() -> serve(socket), "match-session");
                    worker.setDaemon(true);
                    worker.start();
                } catch (IOException error) {
                    if (running) {
                        System.err.println("[tcp] accept 失败：" + error.getMessage());
                    }
                }
            }
        }, "match-acceptor");
        acceptor.setDaemon(true);
        acceptor.start();
        startWatchdog(HEARTBEAT_TIMEOUT_MILLIS);
        System.out.println("[tcp] 对战服务监听 " + port + "（心跳超时 "
                + HEARTBEAT_TIMEOUT_MILLIS / 1000 + "s）");
    }

    private void serve(Socket socket) {
        try (Socket closed = socket;
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(closed.getInputStream(), StandardCharsets.UTF_8))) {
            SocketOutbox sink = new SocketOutbox(closed);
            Session session = new Session(sink);
            synchronized (this) {
                if (running) {
                    sessions.add(session);
                }
            }
            try {
                String line;
                while (running && (line = reader.readLine()) != null) {
                    onLine(session, line);
                }
            } finally {
                sink.close();
                // 正常读完和读取失败都要立即清理房间、通知对手，不等心跳超时。
                onDisconnect(session);
            }
        } catch (IOException error) {
            System.err.println("[tcp] 会话结束：" + error.getMessage());
        } finally {
            synchronized (this) {
                clientSockets.remove(socket);
            }
        }
    }

    public void stop() {
        List<Session> active;
        List<Socket> clients;
        ServerSocket listener;
        ScheduledExecutorService timer;
        synchronized (this) {
            if (!running) {
                return;
            }
            running = false;
            active = new ArrayList<>(sessions);
            clients = new ArrayList<>(clientSockets);
            clientSockets.clear();
            sessions.clear();
            sessionRooms.clear();
            rooms.clear();
            listener = serverSocket;
            timer = watchdog;
        }
        if (timer != null) {
            timer.shutdownNow();
        }
        if (listener != null) {
            try {
                listener.close();
            } catch (IOException ignored) {
                // already closed
            }
        }
        for (Session session : active) {
            session.close();
        }
        for (Socket client : clients) {
            try {
                client.close();
            } catch (IOException ignored) {
                // 连接可能已经由读取线程关闭。
            }
        }
    }

    private String newRoomCode() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        String code;
        do {
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                out.append(alphabet.charAt(random.nextInt(alphabet.length())));
            }
            code = out.toString();
        } while (rooms.containsKey(code));
        return code;
    }
}
