package edu.hitsz.server;

import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.IOException;

/** Independent Java process: TCP 8888 lobby/match + HTTP 8080 /api/ranks. */
public final class ServerMain {
    private ServerMain() {
    }

    public static void main(String[] args) throws Exception {
        int tcpPort = 8888;
        int httpPort = 8080;
        Path dataDir = Paths.get("server-data");
        String storePreference = "auto";

        for (int i = 0; i < args.length - 1; i += 2) {
            switch (args[i]) {
                case "--tcp-port": tcpPort = Integer.parseInt(args[i + 1]); break;
                case "--http-port": httpPort = Integer.parseInt(args[i + 1]); break;
                case "--data": dataDir = Paths.get(args[i + 1]); break;
                case "--store": storePreference = args[i + 1]; break;
                default: throw new IllegalArgumentException("未知参数：" + args[i]);
            }
        }
        if (tcpPort < 1 || tcpPort > 65535 || httpPort < 1 || httpPort > 65535) {
            throw new IllegalArgumentException("端口需为 1..65535");
        }
        if (!"auto".equals(storePreference) && !"sqlite".equals(storePreference)
                && !"file".equals(storePreference)) {
            throw new IllegalArgumentException("--store 只能是 auto / sqlite / file");
        }

        try (Services services = startServices(tcpPort, httpPort,
                RankStoreFactory.create(dataDir, storePreference))) {
            Thread shutdown = new Thread(services::close, "server-shutdown");
            Runtime.getRuntime().addShutdownHook(shutdown);
            try {
                System.out.println("[main] 云榜：" + services.store.description());
                System.out.println("[main] HTTP http://0.0.0.0:" + httpPort + "/api/ranks"
                        + "（模拟器用 http://10.0.2.2:" + httpPort + "）");
                System.out.println("[main] 服务已启动，Ctrl+C 结束");
                new java.util.concurrent.CountDownLatch(1).await();
            } finally {
                try {
                    Runtime.getRuntime().removeShutdownHook(shutdown);
                } catch (IllegalStateException ignored) {
                    // JVM 已进入退出流程，退出钩子会负责关闭。
                }
            }
        }
    }

    /** TCP、HTTP 和存储一起启动；任一步失败，都清理已经打开的资源。 */
    static Services startServices(int tcpPort, int httpPort, RankStore store) throws IOException {
        Services services = new Services(store);
        try {
            services.http = HttpServer.create(new InetSocketAddress(httpPort), 0);
            services.http.createContext("/api/ranks", new CloudRankHandler(store));
            services.http.setExecutor(services.httpWorkers);
            services.http.start();
            services.match.start(tcpPort);
            return services;
        } catch (IOException | RuntimeException | Error error) {
            services.close();
            throw error;
        }
    }

    static final class Services implements AutoCloseable {
        final RankStore store;
        final MatchServer match = new MatchServer();
        final ExecutorService httpWorkers = Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "cloud-http");
            thread.setDaemon(true);
            return thread;
        });
        private final AtomicBoolean closed = new AtomicBoolean();
        private HttpServer http;

        Services(RankStore store) {
            this.store = store;
        }

        @Override
        public void close() {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            if (http != null) {
                http.stop(0);
            }
            match.stop();
            httpWorkers.shutdownNow();
            try {
                store.close();
            } catch (Exception error) {
                System.err.println("[main] 关闭存储失败：" + error.getMessage());
            }
        }
    }
}
