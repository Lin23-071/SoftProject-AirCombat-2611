package edu.hitsz.aircraftwar2026.network;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class SocketClient {

    public interface Listener {
        void onConnected();

        void onMessage(String message);

        void onDisconnected();

        void onFailure(IOException error);
    }

    private final Socket socket = new Socket();
    private boolean started;
    private final ExecutorService sendExecutor =
            Executors.newSingleThreadExecutor();

    private volatile BufferedWriter writer;
    private volatile boolean closed;
    private Listener listener;

    public synchronized void connect(
            String host, int port, Listener listener) {

        if (started) {
            throw new IllegalStateException("连接尝试已经开始");
        }
        started = true;
        this.listener = listener;

        new Thread(() -> {
            try {
                InetSocketAddress address =
                        new InetSocketAddress(host, port);

                socket.connect(address, 5000);
                writer = new BufferedWriter(
                        new OutputStreamWriter(
                                socket.getOutputStream(),
                                StandardCharsets.UTF_8
                        )
                );
                listener.onConnected();

                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                socket.getInputStream(),
                                StandardCharsets.UTF_8
                        )
                )){
                    String message;
                    while((message = reader.readLine())!=null){
                        listener.onMessage(message);
                    }
                }
                listener.onDisconnected();

            } catch (IOException error) {
                listener.onFailure(error);
            } finally {
                close();
            }
        }, "AirCombat-connect").start();
    }

    public synchronized void close() {
        if (closed) {
            return;
        }

        closed = true;
        writer = null;

        try {
            socket.close();
        } catch (IOException error) {
            error.printStackTrace();
        } finally {
            sendExecutor.shutdownNow();
        }
    }

    public synchronized boolean send(String message) {
        if (message == null
                || message.contains("\n")
                || message.contains("\r")) {
            throw new IllegalArgumentException("消息必须是一整行");
        }

        BufferedWriter output = writer;

        if (closed || output == null) {
            return false;
        }

        sendExecutor.execute(() -> {
            if (closed) {
                return;
            }

            try {
                output.write(message); //写入内容
                output.newLine();//补上消息结束的换行
                output.flush();//将缓冲内容交给输出流

            } catch (IOException error) {
                listener.onFailure(error);
                close();
            }
        });

        return true;
    }
}