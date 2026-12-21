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

/**
 * 手机与服务器之间收发消息的工具。
 * connect() 负责连接并持续收消息，send() 负责发消息，close() 负责断开。
 * 这里不判断房间、准备或胜负，只把收到的文本交给调用它的页面处理。
 * 本项目约定一行 JSON 表示一条消息，所以发送时补换行，接收时按行读取。
 */
public final class SocketClient {

    /**
     * 页面通过这个接口告诉 SocketClient：“连接有结果或收到消息时，执行这些代码”。
     * OnlineLobbyActivity 在 connectToServer() 中创建了实现这个接口的对象。
     * 这里调用 onConnected() 等方法，就会执行页面写在对应方法里的代码。
     * 这些调用发生在后台线程；页面里再用 runOnUiThread() 更新按钮和文字。
     */
    public interface Listener {
        // 连接成功，而且发送消息需要的 writer 已经准备好。
        void onConnected();

        // 收到一条完整消息。message 是 JSON 文本，不包含结尾换行。
        void onMessage(String message);

        // 读完服务器最后的数据后，发现对方已关闭连接。
        void onDisconnected();

        // 连接、读取或发送时出现网络错误，error 保存具体原因。
        void onFailure(IOException error);
    }

    // 创建一个连接对象。此时还没有连接服务器，真正连接在下面的 socket.connect()。
    private final Socket socket = new Socket();
    // 记录这个对象是否已经尝试过连接，不表示连接已经成功。
    // 一次失败后要重试，页面会创建新的 SocketClient，而不是重复用这个对象。
    private boolean started;
    // 发消息使用的后台工作线程：一次处理一条发送任务，按提交顺序写出。
    private final ExecutorService sendExecutor =
            Executors.newSingleThreadExecutor();

    // 向服务器写文本的对象，连接成功后才赋值；null 表示当前不能发送。
    // volatile 让读写不同线程中的代码能看到更新后的引用或状态。
    private volatile BufferedWriter writer;
    // true 表示已经调用过关闭流程。
    private volatile boolean closed;
    // 保存页面传进来的结果接收对象，发送线程出错时也要通过它通知页面。
    private Listener listener;

    /**
     * 开始连接服务器，并在连接成功后一直等待服务器消息。
     * host：服务器的 IP 或主机名；port：服务器监听的端口；listener：页面提供的处理方法。
     * new Thread 里的连接和读取在后台执行，因此等待网络时，页面还能响应点击。
     * synchronized 让同一个对象的 connect/send/close 这些同步方法不会被同时执行。
     */
    public synchronized void connect(
            String host, int port, Listener listener) {

        if (started) {
            throw new IllegalStateException("连接尝试已经开始");
        }
        started = true;
        // 左边 this.listener 是本类的成员；右边 listener 是调用方传入的参数。
        this.listener = listener;

        // () -> { ... } 是交给新线程执行的任务；末尾 start() 才真正启动线程。
        new Thread(() -> {
            try {
                // 把服务器地址和端口合成一个 address。这里只准备地址，还没有连接。
                InetSocketAddress address =
                        new InetSocketAddress(host, port);

                // 尝试连接 address，最多等待 5000 毫秒（5 秒）。
                // 等待的是当前后台线程；连不上时会抛 IOException，进入下面的 catch。
                socket.connect(address, 5000);

                // 准备发消息的工具。这里是创建工具，还没有发送任何消息。
                // getOutputStream()：取得向这条连接写“字节”的出口。
                // OutputStreamWriter：把 Java 字符按 UTF-8 转成要发送的字节。
                // BufferedWriter：在外面加一层缓冲，并提供 write/newLine/flush 方法。
                writer = new BufferedWriter(
                        new OutputStreamWriter(
                                socket.getOutputStream(),
                                StandardCharsets.UTF_8
                        )
                );

                // 调用页面实现的 onConnected()，告诉它现在可以发送消息了。
                // 本项目的页面接到通知后，会启用相关按钮并开始心跳检查。
                listener.onConnected();

                // 准备收消息的工具，方向与上面的发送相反：
                // getInputStream() 取得收到的字节；InputStreamReader 按 UTF-8 读成字符；
                // BufferedReader 提供 readLine()，让下面的代码一次取出一行文本。
                // try(...) 表示离开这段代码时自动关闭 reader。
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                socket.getInputStream(),
                                StandardCharsets.UTF_8
                        )
                )){
                    String message;
                    // readLine() 会等待一行消息，读到后保存到 message。
                    // 连接还开着、又没收到换行时，它会继续等这行剩余的内容。
                    // 因此服务器每发完一条 JSON，需要补换行并提交发送缓冲。
                    // 对方关闭连接且已无内容可读时返回 null，循环才结束。
                    while((message = reader.readLine())!=null){
                        // 把刚收到的文本交给页面的 onMessage()，页面再解析 JSON。
                        listener.onMessage(message);
                    }
                }
                // 正常读到连接结束时，告诉页面“服务器已断开”。
                listener.onDisconnected();

            } catch (IOException error) {
                // 网络操作失败时，把异常原因交给页面，由页面显示提示。
                listener.onFailure(error);
            } finally {
                // 无论正常断开还是发生异常，都结束这次连接并清理发送线程。
                close();
            }
        }, "AirCombat-connect").start();
    }

    // 关闭连接。多处代码都可能调用它，所以已经关闭时直接返回。
    public synchronized void close() {
        if (closed) {
            return;
        }

        // 先标记为关闭，并清掉发送对象；后续 send() 就会返回 false。
        closed = true;
        writer = null;

        try {
            // 断开 Socket；后台正在等待的 readLine() 也会退出等待。
            socket.close();
        } catch (IOException error) {
            error.printStackTrace();
        } finally {
            // 停止接收新的发送任务，并请求中断发送线程、取消尚未开始的任务。
            sendExecutor.shutdownNow();
        }
    }

    /**
     * 提交一条要发给服务器的文本消息。
     * 返回 true：本次发送任务已经交给后台线程；不代表服务器已经收到或处理成功。
     * 返回 false：连接尚未准备好或已经关闭，这次没有提交发送任务。
     * 服务端是否确认建房、准备等操作，由页面收到后续消息时再判断。
     */
    public synchronized boolean send(String message) {
        // 本项目按换行区分消息，所以传进来的内容不能自己夹带换行。
        if (message == null
                || message.contains("\n")
                || message.contains("\r")) {
            throw new IllegalArgumentException("消息必须是一整行");
        }

        // 先记住这次使用的 writer，下面提交的后台任务会使用这个 output。
        BufferedWriter output = writer;

        if (closed || output == null) {
            return false;
        }

        // 把下面这段发送工作交给发送线程，当前调用不必等它写完。
        sendExecutor.execute(() -> {
            // 任务可能排了一会儿才开始；如果等待期间已关闭，就不再写出。
            if (closed) {
                return;
            }

            try {
                output.write(message); // 先把消息文字写进缓冲。
                output.newLine(); // 在这条消息末尾补换行，方便对方 readLine() 读取。
                output.flush(); // 把缓冲里的内容交给连接发送，不继续留在缓冲里。

            } catch (IOException error) {
                // 即使 send() 之前返回 true，实际写出仍可能失败；这里通知页面处理。
                listener.onFailure(error);
                close();
            }
        });

        return true;
    }
}
