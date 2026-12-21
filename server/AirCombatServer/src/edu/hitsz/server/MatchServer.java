package edu.hitsz.server;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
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
    private final SecureRandom random = new SecureRandom();
    private volatile boolean running = true;
    private ServerSocket serverSocket;
    private ScheduledExecutorService watchdog;

    /** Line-oriented protocol entry point; also used directly by the self-test. */
    public synchronized void onLine(Session session, String line) {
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
                    Room room = sessionRooms.get(session);
                    if (room != null) {
                        session.send(Packets.abort(room, "心跳超时"));
                    }
                    disconnect(session, "心跳超时");
                    session.close();
                }
            }
        }, 1000, 1000, TimeUnit.MILLISECONDS);
    }

    public void start(int port) throws IOException {
        serverSocket = new ServerSocket(port);
        Thread acceptor = new Thread(() -> {
            while (running) {
                try {
                    Socket socket = serverSocket.accept();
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
                     new InputStreamReader(closed.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter writer = new BufferedWriter(
                     new OutputStreamWriter(closed.getOutputStream(), StandardCharsets.UTF_8))) {
            Session.Sink sink = new Session.Sink() {
                @Override
                public synchronized void send(String line) {
                    try {
                        writer.write(line);
                        writer.newLine();
                        writer.flush();
                    } catch (IOException error) {
                        System.err.println("[tcp] 发送失败：" + error.getMessage());
                    }
                }

                @Override
                public void close() {
                    try {
                        closed.close();
                    } catch (IOException ignored) {
                        // socket already gone
                    }
                }
            };
            Session session = new Session(sink);
            synchronized (this) {
                sessions.add(session);
            }
            String line;
            while ((line = reader.readLine()) != null) {
                onLine(session, line);
            }
            onDisconnect(session);
        } catch (IOException error) {
            System.err.println("[tcp] 会话结束：" + error.getMessage());
        }
    }

    public synchronized void stop() {
        running = false;
        if (watchdog != null) {
            watchdog.shutdownNow();
        }
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // already closed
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
