package edu.hitsz.server;

/** One TCP connection; identity is bound by the server, never by a client-supplied player_id. */
public final class Session {
    public interface Sink {
        void send(String line);
        void close();
    }

    private final Sink sink;
    private String playerId;
    private volatile long lastSeenMillis = System.currentTimeMillis();

    public Session(Sink sink) {
        this.sink = sink;
    }

    public String playerId() {
        return playerId;
    }

    public void bindPlayerId(String id) {
        this.playerId = id;
    }

    public void touch() {
        lastSeenMillis = System.currentTimeMillis();
    }

    public long lastSeenMillis() {
        return lastSeenMillis;
    }

    public void send(String line) {
        sink.send(line);
    }

    public void close() {
        sink.close();
    }
}
