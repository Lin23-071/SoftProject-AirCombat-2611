package edu.hitsz.server;

import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** 每个连接有自己的发送线程；一个手机接收慢，不会拖住其他房间。 */
final class SocketOutbox implements Session.Sink {
    private static final String END = new String("end-of-outbox");
    private final Socket socket;
    private final OutputStream output;
    private final BlockingQueue<String> pending;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicBoolean closingRequested = new AtomicBoolean();
    private final Thread sender;

    SocketOutbox(Socket socket) throws IOException {
        this(socket, socket.getOutputStream(), 128);
    }

    // 测试可以传入一个暂停写入的输出流，模拟手机一直不接收消息。
    SocketOutbox(Socket socket, OutputStream output, int capacity) {
        this.socket = socket;
        this.output = output;
        pending = new ArrayBlockingQueue<>(capacity);
        sender = new Thread(this::writeLoop, "match-sender");
        sender.setDaemon(true);
        sender.start();
    }

    @Override
    public void send(String line) {
        if (closingRequested.get()) {
            return;
        }
        // 房间处理线程只放入待发消息，真正的网络写入由 sender 完成。
        if (!pending.offer(line) && closingRequested.compareAndSet(false, true)) {
            // 消息积压过多就断开该连接，避免队列一直增长。关闭也放在后台完成。
            Thread closer = new Thread(this::close, "match-slow-client-close");
            closer.setDaemon(true);
            closer.start();
        }
    }

    private void writeLoop() {
        try {
            while (!closed.get()) {
                String line = pending.take();
                if (line == END) {
                    break;
                }
                output.write((line + "\n").getBytes(StandardCharsets.UTF_8));
                output.flush();
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (IOException error) {
            if (!closed.get()) {
                System.err.println("[tcp] 发送失败：" + error.getMessage());
            }
        } finally {
            close();
        }
    }

    @Override
    public void closeAfterSending() {
        if (!closingRequested.compareAndSet(false, true)) {
            return;
        }
        // 心跳超时时先发送已经排队的 ABORT；最多等一秒，仍发不完就直接断开。
        if (!pending.offer(END)) {
            close();
        } else {
            CompletableFuture.delayedExecutor(1, TimeUnit.SECONDS).execute(this::close);
        }
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        closingRequested.set(true);
        pending.clear();
        sender.interrupt();
        try {
            // 关闭 socket 会同时唤醒正在等消息的读取线程和卡在写入上的发送线程。
            socket.close();
        } catch (IOException ignored) {
            // 已断开的连接不需要再次处理。
        }
    }
}
