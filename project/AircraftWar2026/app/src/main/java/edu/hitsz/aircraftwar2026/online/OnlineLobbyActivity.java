package edu.hitsz.aircraftwar2026.online;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.util.Log;
import android.widget.Button;
import android.widget.RadioGroup;
import java.io.IOException;
import org.json.JSONException;
import org.json.JSONObject;
import androidx.appcompat.app.AppCompatActivity;
import edu.hitsz.aircraftwar2026.network.SocketClient;
import edu.hitsz.aircraftwar2026.network.LobbyRequests;
import edu.hitsz.aircraftwar2026.network.LobbyMessages;
import edu.hitsz.aircraftwar2026.network.RoomState;
import edu.hitsz.aircraftwar2026.network.MatchStart;
import edu.hitsz.aircraftwar2026.network.MatchMessages;
import edu.hitsz.aircraftwar2026.network.MatchResult;
import edu.hitsz.aircraftwar2026.network.HeartbeatMonitor;
import edu.hitsz.aircraftwar2026.R;

// 职责：联机客户端协调入口：静态大厅 XML 管建连、建房、入房和准备；收到 START 后切到游戏 XML 并继续持有同一个 Socket。负责消息分发、心跳、主线程状态更新和生命周期清理。
public class OnlineLobbyActivity extends AppCompatActivity {

    private EditText hostInput;
    private EditText portInput;
    private TextView statusText;
    private Button connectButton;
    private Button sendButton;
    private Button createRoomButton;
    private Button joinRoomButton;
    private EditText roomCodeInput;
    private RadioGroup difficultyGroup;
    private TextView roomStateText;
    private Button readyButton;
    // 大厅状态仅在 UI 主线程修改，网络线程通过 runOnUiThread 提交事件。
    private final LobbySession session = new LobbySession();
    // 这个 Handler 只负责主线程定时和状态处理，不执行阻塞 Socket 读写。
    private final Handler requestHandler = new Handler(Looper.getMainLooper());
    private Runnable requestTimeout;
    private final HeartbeatMonitor heartbeat = new HeartbeatMonitor();
    private Runnable heartbeatTick;
    // 手动测试 PING 的编号独立于自动心跳，避免自动回复反复覆盖页面提示。
    private String manualPingId;
    // 当前连接身份；回调捕获的 attempt 必须与它相同，旧连接消息才不会串入新会话。
    private SocketClient socketClient;
    // 生命周期守卫：销毁后拒绝异步回调，非前台时不接受新的开局或跳转。
    private boolean destroyed;
    private boolean resumed;
    // START 后切换静态布局：游戏画面与对局状态各自封装，同一个 Activity 继续持有连接。
    private OnlineGameScreen gameScreen;
    private OnlineMatchState matchState;
    // 结算页只允许启动一次，重复 RESULT 不会重复录名。
    private boolean resultOpened;

    // 加载静态大厅 XML，绑定控件和内部类监听器，按初始会话状态渲染按钮。
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_online_lobby);

        hostInput = findViewById(R.id.input_server_host);
        portInput = findViewById(R.id.input_server_port);
        statusText = findViewById(R.id.text_connection_status);

        connectButton = findViewById(R.id.button_connect);
        connectButton.setOnClickListener(new ConnectClickListener());
        sendButton = findViewById(R.id.button_send_test);
        sendButton.setOnClickListener(new SendClickListener());
        roomCodeInput = findViewById(R.id.input_room_code);
        difficultyGroup = findViewById(R.id.group_online_difficulty);
        createRoomButton = findViewById(R.id.button_create_room);
        joinRoomButton = findViewById(R.id.button_join_room);
        View.OnClickListener roomListener = new RoomClickListener();
        createRoomButton.setOnClickListener(roomListener);
        joinRoomButton.setOnClickListener(roomListener);
        roomStateText = findViewById(R.id.text_room_state);
        readyButton = findViewById(R.id.button_room_ready);
        readyButton.setOnClickListener(new ReadyClickListener());
        findViewById(R.id.button_online_back)
                .setOnClickListener(new BackClickListener());
        renderLobby();
    }

    // 职责：返回按钮监听：结束当前页面，由生命周期清理连接或其他页面资源。
    private class BackClickListener implements View.OnClickListener {

        // 返回按钮监听：结束当前页面，由生命周期清理连接或其他页面资源。
        @Override
        public void onClick(View view) {
            finish();
        }
    }

    // 职责：连接按钮监听：交给输入校验流程，不在点击回调里阻塞连接。
    private class ConnectClickListener implements View.OnClickListener {

        // 连接按钮监听：交给输入校验流程，不在点击回调里阻塞连接。
        @Override
        public void onClick(View view) {
            checkConnectionInput();
        }
    }

    // 职责：手动连通检查按钮：生成独立 PING，不改变房间准备状态。
    private class SendClickListener implements View.OnClickListener {

        // 手动连通检查按钮：生成独立 PING，不改变房间准备状态。
        @Override
        public void onClick(View view) {
            try {
                sendRequest(LobbyRequests.ping(), R.string.online_send_queued);
            } catch (JSONException error) {
                showEncodingFailure(error);
            }
        }
    }

    // 职责：建房与入房按钮共用监听：先检查会话，再按按钮类型构造请求并等待服务端确认。
    private class RoomClickListener implements View.OnClickListener {
        // 建房与入房按钮共用监听：先检查会话，再按按钮类型构造请求并等待服务端确认。
        @Override
        public void onClick(View view) {
            if (!session.canRequestRoom()) {
                return;
            }
            roomCodeInput.setError(null);
            String difficulty = selectedDifficulty();
            try {
                if (view.getId() == R.id.button_create_room) {
                    sendTrackedRequest(LobbyRequests.createRoom(difficulty),
                            R.string.online_create_queued, false);
                } else {
                    String roomCode = roomCodeInput.getText().toString().trim();
                    if (roomCode.isEmpty()) {
                        roomCodeInput.setError(getString(R.string.online_room_required));
                        roomCodeInput.requestFocus();
                        return;
                    }
                    sendTrackedRequest(LobbyRequests.joinRoom(roomCode, difficulty),
                            R.string.online_join_queued, false);
                }
            } catch (JSONException error) {
                showEncodingFailure(error);
            }
        }
    }

    // 职责：准备按钮监听：发送 READY 后等待确认，禁止连续重复点击。
    private class ReadyClickListener implements View.OnClickListener {
        // 准备按钮监听：发送 READY 后等待确认，禁止连续重复点击。
        @Override
        public void onClick(View view) {
            if (!session.canReady()) {
                return;
            }
            try {
                sendTrackedRequest(LobbyRequests.ready(session.getRoom().roomCode),
                        R.string.online_ready_queued, true);
            } catch (JSONException error) {
                showEncodingFailure(error);
            }
        }
    }

    // 发送建房、入房或准备请求，成功入队后登记 request_id，并启动 8 秒确认超时；超时断开，避免不确定的房间状态被继续使用。
    private void sendTrackedRequest(String request, int queuedText, boolean ready)
            throws JSONException {
        String requestId = LobbyMessages.requiredText(new JSONObject(request), "request_id");
        SocketClient client = socketClient;
        if (client == null || !session.isConnected() || !client.send(request)) {
            statusText.setText(R.string.online_send_unavailable);
            return;
        }
        if (ready) {
            session.beginReadyRequest(requestId);
        } else {
            session.beginRoomRequest(requestId);
        }
        Log.d("OnlineLobby", "房间请求已排队：" + request);
        renderLobby();
        statusText.setText(queuedText);
        cancelRequestTimeout();
        requestTimeout = () -> {
            if (destroyed || socketClient != client || !session.matchesPending(requestId)) {
                return;
            }
            // Membership is uncertain after a timeout. Reconnect rather than issue
            // another room request on a possibly already joined connection.
            endConnection(R.string.online_room_timeout);
        };
        requestHandler.postDelayed(requestTimeout, 8000);
    }

    // 移除上一条房间操作的确认计时，防止成功后仍被旧超时任务关闭连接。
    private void cancelRequestTimeout() {
        if (requestTimeout != null) {
            requestHandler.removeCallbacks(requestTimeout);
            requestTimeout = null;
        }
    }

    // 将单选按钮转换为协议约定的 easy、normal 或 hard。
    private String selectedDifficulty() {
        int selectedId = difficultyGroup.getCheckedRadioButtonId();
        if (selectedId == R.id.radio_online_easy) {
            return "easy";
        }
        if (selectedId == R.id.radio_online_hard) {
            return "hard";
        }
        return "normal";
    }

    // 发送手动 PING 并保存独立请求编号；手动确认与自动心跳分开识别。
    private void sendRequest(String request, int queuedText) throws JSONException {
        String requestId = LobbyMessages.requiredText(new JSONObject(request), "request_id");
        SocketClient client = socketClient;
        if (client != null && client.send(request)) {
            manualPingId = requestId;
            Log.d("OnlineLobby", "请求已排队：" + request);
            statusText.setText(queuedText);
        } else {
            statusText.setText(R.string.online_send_unavailable);
        }
    }

    // 记录请求编码异常并显示失败，不把尚未生成的请求当成已经发送。
    private void showEncodingFailure(JSONException error) {
        Log.e("OnlineLobby", "请求编码失败", error);
        statusText.setText(R.string.online_request_invalid);
    }

    // 以 LobbySession 为唯一依据更新按钮、难度、房间与准备文案；等待确认期间禁止重复操作。
    private void renderLobby() {
        sendButton.setEnabled(session.isConnected());
        createRoomButton.setEnabled(session.canRequestRoom());
        joinRoomButton.setEnabled(session.canRequestRoom());
        readyButton.setEnabled(session.canReady());

        RoomState room = session.getRoom();
        boolean editable = room == null && !session.hasPendingRequest();
        roomCodeInput.setEnabled(editable);
        for (int i = 0; i < difficultyGroup.getChildCount(); i++) {
            difficultyGroup.getChildAt(i).setEnabled(editable);
        }
        // 房主独自在房间时，按钮说明为什么暂时不能准备；对手加入后自动更新。
        if (room != null && room.members.size() < 2) {
            readyButton.setText(R.string.online_waiting_opponent);
        } else {
            readyButton.setText(room != null && room.isSelfReady()
                    ? R.string.online_already_ready : R.string.online_ready);
        }
        if (room == null) {
            roomStateText.setText(R.string.online_no_room);
            return;
        }
        roomCodeInput.setText(room.roomCode);
        int checkedId = "easy".equals(room.difficulty) ? R.id.radio_online_easy
                : "hard".equals(room.difficulty) ? R.id.radio_online_hard
                : R.id.radio_online_normal;
        difficultyGroup.check(checkedId);
        String difficulty = getString("easy".equals(room.difficulty) ? R.string.difficulty_easy
                : "hard".equals(room.difficulty) ? R.string.difficulty_hard
                : R.string.difficulty_normal);
        StringBuilder text = new StringBuilder(getString(R.string.online_room_summary,
                room.roomCode, difficulty, room.members.size()));
        for (RoomState.Member member : room.members) {
            String who = getString(room.playerId.equals(member.playerId)
                    ? R.string.online_self : R.string.online_opponent);
            String state = getString(member.ready
                    ? R.string.online_member_ready : R.string.online_member_unready);
            text.append('\n').append(getString(R.string.online_room_member,
                    who, member.playerId, state));
        }
        roomStateText.setText(text.toString());
    }

    // 验证主机非空、端口是 1 至 65535 的整数；已有连接实例时不重复建连。
    private void checkConnectionInput() {
        if (socketClient != null) {
            return;
        }
        String host = hostInput.getText().toString().trim();
        String portText = portInput.getText().toString().trim();

        hostInput.setError(null);
        portInput.setError(null);
        statusText.setText(R.string.online_status_idle);

        if (host.isEmpty()) {
            hostInput.setError(getString(R.string.online_host_required));
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException error) {
            portInput.setError(getString(R.string.online_port_invalid));
            return;
        }

        if (port < 1 || port > 65535) {
            portInput.setError(getString(R.string.online_port_invalid));
            return;
        }

        connectToServer(host, port);
    }

    // 统一启用或锁定地址、端口与连接按钮，防止建连中修改目标。
    private void setInputsEnabled(boolean enabled) {
        hostInput.setEnabled(enabled);
        portInput.setEnabled(enabled);
        connectButton.setEnabled(enabled);
    }

    // 创建本轮 SocketClient 并注册回调。每个回调先回主线程，再检查 destroyed 与当前连接身份，避免旧连接覆盖新状态。
    private void connectToServer(String host, int port) {
        stopHeartbeat();
        SocketClient attempt = new SocketClient();
        socketClient = attempt;

        setInputsEnabled(false);
        session.disconnect();
        cancelRequestTimeout();
        renderLobby();
        statusText.setText(
                getString(R.string.online_connecting, host, port)
        );

        attempt.connect(host, port, new SocketClient.Listener() {

            // 网络线程通知建连完成：切回主线程后确认仍是当前连接，启用会话并启动心跳。
            @Override
            public void onConnected() {
                runOnUiThread(() -> {
                    if (destroyed || socketClient != attempt) {
                        return;
                    }
                    session.connect();
                    startHeartbeat(attempt);
                    renderLobby();

                    statusText.setText(
                            getString(R.string.online_connected, host, port)
                    );
                });
            }

            // 网络线程报告连接或写入失败：切回主线程清理当前连接并显示可重试状态。
            @Override
            public void onFailure(IOException error) {
                runOnUiThread(() -> {
                    if (destroyed || socketClient != attempt) {
                        return;
                    }

                    Log.e("OnlineLobby", "连接失败", error);
                    endConnection(R.string.online_connection_failed);
                });
            }

            // 网络线程每次收到完整一行JSON就切换回主线程后分发；旧连接或已销毁页面的消息直接忽略。
            @Override
            public void onMessage(String message) {
                runOnUiThread(() -> {
                    if (destroyed || socketClient != attempt) {
                        return;
                    }

                    Log.d("OnlineLobby", "收到消息：" + message);

                    handleServerMessage(message);
                });
            }

            // 远端 EOF 通知：在主线程结束当前连接，停止心跳并恢复或中断对应页面。
            @Override
            public void onDisconnected() {
                runOnUiThread(() -> {
                    if (destroyed || socketClient != attempt) {
                        return;
                    }

                    endConnection(R.string.online_disconnected);
                });
            }
        });
    }

    // 按 type 分发 PONG、房间、START、对手比分、RESULT、ABORT 和 ERROR；解析格式与当前状态都通过才生效。
    private void handleServerMessage(String message) {
        try {
            JSONObject packet = new JSONObject(message);
            Object rawType = packet.opt("type");
            if (!(rawType instanceof String) || ((String) rawType).trim().isEmpty()) {
                throw new JSONException("type 必须是非空字符串");
            }

            String type = (String) rawType;
            JSONObject payload = packet.getJSONObject("payload");

            // 心跳确认：只认可本轮编号；自动确认不覆盖房间或对战提示。
            if ("PONG".equals(type)) {
                String requestId = LobbyMessages.requiredText(packet, "request_id");
                if (heartbeat.recordPong(requestId, SystemClock.elapsedRealtime())) {
                    Log.d("OnlineLobby", "自动心跳已确认");
                } else if (requestId.equals(manualPingId)) {
                    manualPingId = null;
                    if (gameScreen == null && !session.hasPendingRequest()) {
                        showStatus(getString(R.string.online_pong_received));
                    }
                } else {
                    Log.w("OnlineLobby", "忽略未匹配或过期的 PONG");
                }
            } else if ("START".equals(type)) {
                MatchStart match = LobbyMessages.readStart(packet);
                if (!resumed || !session.startMatch(match)) {
                    Log.w("OnlineLobby", "忽略重复或不匹配的开局通知");
                    return;
                }
                cancelRequestTimeout();
                showOnlineGame(match);
            } else if ("OPPONENT_SCORE".equals(type) || "OPPONENT_OVER".equals(type)) {
                if (matchState == null) return;
                MatchMessages.OpponentUpdate update = MatchMessages.readOpponent(packet,
                        "OPPONENT_OVER".equals(type));
                if (matchState.recordOpponent(update.matchId, update.playerId,
                        update.score, update.seq, update.ended)) {
                    gameScreen.renderMatch(matchState);
                }
            } else if ("RESULT".equals(type)) {
                if (matchState == null) return;
                MatchResult result = MatchMessages.readResult(packet);
                if (matchState.acceptResult(result)) {
                    gameScreen.renderMatch(matchState);
                    openAcceptedResult();
                } else {
                    Log.w("OnlineLobby", "忽略重复、过早或不匹配的结算结果");
                }
            } else if ("ROOM_STATE".equals(type)) {
                RoomState room = LobbyMessages.readRoomState(packet);
                if (!session.applyRoomState(room, packet.optString("request_id", ""))) {
                    Log.w("OnlineLobby", "忽略不匹配的房间状态");
                    return;
                }
                if (!session.hasPendingRequest()) {
                    cancelRequestTimeout();
                }
                renderLobby();
                statusText.setText(R.string.online_room_updated);
            } else if ("ABORT".equals(type)) {
                if (!session.acceptsAbort(LobbyMessages.requiredText(packet, "room_code"),
                        packet.optString("match_id", ""))) {
                    Log.w("OnlineLobby", "忽略其他房间或对局的中断消息");
                    return;
                }
                String reason = payload.optString("message", getString(R.string.online_abort_default));
                endConnection(getString(R.string.online_match_aborted, reason));
            } else if ("ERROR".equals(type)) {
                if (session.rejectRequest(packet.optString("request_id", ""))) {
                    cancelRequestTimeout();
                    renderLobby();
                }
                String detail = payload.optString(
                        "message", getString(R.string.online_error_unknown));
                if (detail.trim().isEmpty()) {
                    detail = getString(R.string.online_error_unknown);
                }
                showStatus(getString(R.string.online_server_error, detail));
            } else {
                showStatus(getString(R.string.online_message_unsupported, type));
            }
        } catch (JSONException error) {
            Log.w("OnlineLobby", "消息解析失败", error);
            showStatus(getString(R.string.online_message_invalid));
        }
    }

    // 接收已确认的 START，建立本局状态并切换静态游戏布局；复用现有连接，不另开 Socket。
    private void showOnlineGame(MatchStart match) {
        matchState = new OnlineMatchState(match, session.getRoom().playerId);
        // Keep the same Activity and socket alive while replacing the XML screen.
        setContentView(R.layout.activity_online_game);
        gameScreen = new OnlineGameScreen(findViewById(R.id.online_game_container),
                match, getIntent().getBooleanExtra("music_on", true), this::finish,
                this::publishLocalState);
        gameScreen.resume();
    }

    // 接收主线程上的分数快照，由 OnlineMatchState 判断是否有新变化，再编码 SCORE 或 GAME_OVER；不在这里读取 GameCore 的可变集合。
    private void publishLocalState(int score, boolean ended) {
        if (destroyed || matchState == null || socketClient == null) return;
        OnlineMatchState.LocalUpdate update = matchState.recordLocal(score, ended);
        if (update == null) return;
        try {
            String message = LobbyRequests.score(matchState.start.matchId,
                    update.score, update.seq, update.ended);
            if (!socketClient.send(message)) {
                endConnection(R.string.online_connection_failed);
                return;
            }
            gameScreen.renderMatch(matchState);
        } catch (JSONException error) {
            Log.e("OnlineLobby", "得分消息编码失败", error);
            endConnection(R.string.online_request_invalid);
        }
    }

    // 只打开一次有效结算页：停止心跳和超时，关闭本局连接，将结果放进 Intent 后结束当前页。
    private void openAcceptedResult() {
        if (resultOpened || destroyed || !resumed || isFinishing()) return;
        resultOpened = true;
        // The authoritative result is already stored in matchState. Deliberately
        // close the finished match without treating it as an interruption.
        SocketClient completed = socketClient;
        socketClient = null;
        stopHeartbeat();
        cancelRequestTimeout();
        session.disconnect();
        if (completed != null) completed.close();
        startActivity(OnlineResultActivity.createIntent(this, matchState));
        finish();
    }

    // 按当前处于大厅还是游戏选择提示位置，避免仍向旧大厅控件写入状态。
    private void showStatus(String text) {
        if (gameScreen != null) {
            gameScreen.showStatus(text);
        } else {
            statusText.setText(text);
        }
    }

    // 统一异常或主动中断出口：清理心跳、确认计时和会话，关闭 Socket；已开局则冻结本局，不伪装成正常结算。
    private void endConnection(int message) {
        endConnection(getString(message));
    }

    // 统一异常或主动中断出口：清理心跳、确认计时和会话，关闭 Socket；已开局则冻结本局，不伪装成正常结算。
    private void endConnection(String message) {
        stopHeartbeat();
        if (matchState != null) matchState.abort();
        SocketClient current = socketClient;
        socketClient = null;
        cancelRequestTimeout();
        session.disconnect();
        if (current != null) {
            current.close();
        }
        if (gameScreen != null) {
            gameScreen.interrupt(message);
        } else {
            setInputsEnabled(true);
            renderLobby();
            statusText.setText(message);
        }
    }

    // 主线程每秒检查一次状态，到期发自动 PING；15 秒没有匹配 PONG 则中断。计时用 elapsedRealtime，不随系统日期变化。
    private void startHeartbeat(SocketClient attempt) {
        stopHeartbeat();
        heartbeat.start(SystemClock.elapsedRealtime());
        heartbeatTick = new Runnable() {
            // 心跳定时回调：先检查页面和连接仍有效，再判断超时或发送时机，最后安排下一次检查。
            @Override public void run() {
                if (destroyed || socketClient != attempt || !session.isConnected()) {
                    stopHeartbeat();
                    return;
                }
                long now = SystemClock.elapsedRealtime();
                if (heartbeat.isTimedOut(now)) {
                    endConnection(R.string.online_heartbeat_timeout);
                    return;
                }
                if (heartbeat.shouldPing(now)) {
                    try {
                        String ping = LobbyRequests.ping();
                        String requestId = LobbyMessages.requiredText(new JSONObject(ping), "request_id");
                        if (!attempt.send(ping)) {
                            endConnection(R.string.online_connection_failed);
                            return;
                        }
                        heartbeat.recordPing(requestId, now);
                    } catch (JSONException error) {
                        Log.e("OnlineLobby", "心跳编码失败", error);
                        endConnection(R.string.online_request_invalid);
                        return;
                    }
                }
                requestHandler.postDelayed(this, 1_000);
            }
        };
        requestHandler.postDelayed(heartbeatTick, 1_000);
    }

    // 取消本轮定时任务和待确认心跳，同时清除手动 PING 编号，避免跨连接复用。
    private void stopHeartbeat() {
        if (heartbeatTick != null) {
            requestHandler.removeCallbacks(heartbeatTick);
            heartbeatTick = null;
        }
        heartbeat.stop();
        manualPingId = null;
    }

    // 标记页面已回前台；游戏画面可恢复时交给 OnlineGameScreen 处理。
    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (gameScreen != null) {
            gameScreen.resume();
        }
    }

    // 离开前台时结束仍有效的联机连接；本轮策略是中断对局，不实现后台断线续玩。
    @Override
    protected void onPause() {
        resumed = false;
        if (socketClient != null) {
            endConnection(R.string.online_background_abort);
        }
        super.onPause();
    }

    // 标记页面销毁并取消所有回调，关闭画面音频和 Socket，避免线程继续访问旧 Activity。
    @Override
    protected void onDestroy() {
        destroyed = true;
        stopHeartbeat();
        cancelRequestTimeout();
        session.disconnect();
        if (gameScreen != null) {
            gameScreen.close();
        }

        if (socketClient != null) {
            socketClient.close();
            socketClient = null;
        }

        super.onDestroy();
    }
}
