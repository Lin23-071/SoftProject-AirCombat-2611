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
    private final LobbySession session = new LobbySession();
    private final Handler requestHandler = new Handler(Looper.getMainLooper());
    private Runnable requestTimeout;
    private final HeartbeatMonitor heartbeat = new HeartbeatMonitor();
    private Runnable heartbeatTick;
    private String manualPingId;
    private SocketClient socketClient;
    private boolean destroyed;
    private boolean resumed;
    private OnlineGameScreen gameScreen;
    private OnlineMatchState matchState;
    private boolean resultOpened;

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

    private class BackClickListener implements View.OnClickListener {

        @Override
        public void onClick(View view) {
            finish();
        }
    }

    private class ConnectClickListener implements View.OnClickListener {

        @Override
        public void onClick(View view) {
            checkConnectionInput();
        }
    }

    private class SendClickListener implements View.OnClickListener {

        @Override
        public void onClick(View view) {
            try {
                sendRequest(LobbyRequests.ping(), R.string.online_send_queued);
            } catch (JSONException error) {
                showEncodingFailure(error);
            }
        }
    }

    private class RoomClickListener implements View.OnClickListener {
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

    private class ReadyClickListener implements View.OnClickListener {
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

    private void cancelRequestTimeout() {
        if (requestTimeout != null) {
            requestHandler.removeCallbacks(requestTimeout);
            requestTimeout = null;
        }
    }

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

    private void showEncodingFailure(JSONException error) {
        Log.e("OnlineLobby", "请求编码失败", error);
        statusText.setText(R.string.online_request_invalid);
    }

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
        readyButton.setText(room != null && room.isSelfReady()
                ? R.string.online_already_ready : R.string.online_ready);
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

    private void setInputsEnabled(boolean enabled) {
        hostInput.setEnabled(enabled);
        portInput.setEnabled(enabled);
        connectButton.setEnabled(enabled);
    }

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

    private void handleServerMessage(String message) {
        try {
            JSONObject packet = new JSONObject(message);
            Object rawType = packet.opt("type");
            if (!(rawType instanceof String) || ((String) rawType).trim().isEmpty()) {
                throw new JSONException("type 必须是非空字符串");
            }

            String type = (String) rawType;
            JSONObject payload = packet.getJSONObject("payload");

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

    private void showOnlineGame(MatchStart match) {
        matchState = new OnlineMatchState(match, session.getRoom().playerId);
        // Keep the same Activity and socket alive while replacing the XML screen.
        setContentView(R.layout.activity_online_game);
        gameScreen = new OnlineGameScreen(findViewById(R.id.online_game_container),
                match, getIntent().getBooleanExtra("music_on", true), this::finish,
                this::publishLocalState);
        gameScreen.resume();
    }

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

    private void showStatus(String text) {
        if (gameScreen != null) {
            gameScreen.showStatus(text);
        } else {
            statusText.setText(text);
        }
    }

    private void endConnection(int message) {
        endConnection(getString(message));
    }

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

    private void startHeartbeat(SocketClient attempt) {
        stopHeartbeat();
        heartbeat.start(SystemClock.elapsedRealtime());
        heartbeatTick = new Runnable() {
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

    private void stopHeartbeat() {
        if (heartbeatTick != null) {
            requestHandler.removeCallbacks(heartbeatTick);
            heartbeatTick = null;
        }
        heartbeat.stop();
        manualPingId = null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (gameScreen != null) {
            gameScreen.resume();
        }
    }

    @Override
    protected void onPause() {
        resumed = false;
        if (socketClient != null) {
            endConnection(R.string.online_background_abort);
        }
        super.onPause();
    }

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
