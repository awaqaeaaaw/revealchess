
package com.revealchess.client.websocket;

import java.io.IOException;
import java.net.URI;
import java.util.Timer;
import java.util.TimerTask;
import java.util.function.Consumer;

import com.google.gson.JsonObject;
import com.revealchess.common.util.JsonUtil;

import jakarta.websocket.ClientEndpoint;
import jakarta.websocket.CloseReason;
import jakarta.websocket.ContainerProvider;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.WebSocketContainer;

/**
 * WebSocket 客户端
 * 使用 JSR 356 标准 API，负责与服务器通信
 * 支持心跳检测（ping/pong）
 */
@ClientEndpoint
public class GameClient {

    private final String serverUrl;
    private String nickname;
    private Session session;
    private Consumer<String> onMessageCallback;
    private Runnable onOpenCallback;
    private Runnable onCloseCallback;
    private Timer heartbeatTimer;

    // 心跳间隔（毫秒）
    private static final long HEARTBEAT_INTERVAL_MS = 10_000;

    public GameClient(String serverUrl) {
        this.serverUrl = serverUrl;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    /** 连接服务器 */
    public void connect() {
        try {
            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            container.connectToServer(this, URI.create(serverUrl));
        } catch (Exception e) {
            System.err.println("连接失败: " + e.getMessage());
        }
    }

    /** 断开连接 */
    public void disconnect() {
        stopHeartbeat();
        if (session != null && session.isOpen()) {
            try { session.close(); }
            catch (IOException e) { System.err.println("断开失败: " + e.getMessage()); }
        }
    }

    @OnOpen
    public void onOpen(Session session) {
        this.session = session;
        System.out.println("已连接到服务器: " + serverUrl);
        startHeartbeat();
        if (onOpenCallback != null) onOpenCallback.run();
    }

    @OnMessage
    public void onMessage(String message) {
        System.out.println("收到消息: " + message);
        if (onMessageCallback != null) onMessageCallback.accept(message);
    }

    @OnClose
    public void onClose(Session session, CloseReason reason) {
        stopHeartbeat();
        System.out.println("连接已关闭: " + reason.getReasonPhrase());
        if (onCloseCallback != null) onCloseCallback.run();
    }

    @OnError
    public void onError(Session session, Throwable error) {
        System.err.println("连接错误: " + error.getMessage());
    }

    // ========== 心跳检测 ==========

    /** 启动心跳定时器 */
    private void startHeartbeat() {
        stopHeartbeat();
        heartbeatTimer = new Timer("HeartbeatTimer", true);
        heartbeatTimer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                sendPing();
            }
        }, HEARTBEAT_INTERVAL_MS, HEARTBEAT_INTERVAL_MS);
    }

    /** 停止心跳定时器 */
    private void stopHeartbeat() {
        if (heartbeatTimer != null) {
            heartbeatTimer.cancel();
            heartbeatTimer = null;
        }
    }

    /** 发送 ping 消息 */
    private void sendPing() {
        if (session != null && session.isOpen()) {
            JsonObject ping = JsonUtil.createMessage("ping");
            ping.addProperty("timestamp", System.currentTimeMillis());
            try {
                session.getBasicRemote().sendText(ping.toString());
                System.out.println("发送 ping: timestamp=" + ping.get("timestamp").getAsLong());
            } catch (IOException e) {
                System.err.println("发送心跳失败: " + e.getMessage());
            }
        }
    }

    // ========== 消息发送（设计文档协议）==========

    /** 发送 startMatch - 开始匹配 */
    public void sendMatchRequest() {
        JsonObject msg = JsonUtil.createMessage("startMatch");
        if (nickname != null) {
            msg.addProperty("nickname", nickname);
        }
        sendMessage(msg.toString());
    }

    /** 发送 cancelMatch - 取消匹配 */
    public void sendCancelMatch() {
        sendMessage(JsonUtil.createMessage("cancelMatch").toString());
    }

    /** 发送 move - 走子（设计文档：fromX/fromY/toX/toY/isFlip） */
    public void sendMove(int fromX, int fromY, int toX, int toY, boolean isFlip) {
        JsonObject msg = JsonUtil.createMessage("move");
        msg.addProperty("fromX", fromX);
        msg.addProperty("fromY", fromY);
        msg.addProperty("toX", toX);
        msg.addProperty("toY", toY);
        msg.addProperty("isFlip", isFlip);
        sendMessage(msg.toString());
    }

    /** 发送 Resign - 认输 */
    public void sendResign() {
        sendMessage(JsonUtil.createMessage("Resign").toString());
    }

    /** 发送 Ready - 准备就绪 */
    public void sendReady() {
        sendMessage(JsonUtil.createMessage("Ready").toString());
    }

    public void sendMessage(String message) {
        if (session != null && session.isOpen()) {
            try { session.getBasicRemote().sendText(message); }
            catch (IOException e) { System.err.println("发送失败: " + e.getMessage()); }
        } else {
            System.err.println("未连接到服务器");
        }
    }

    // ========== 回调设置 ==========

    public void setOnMessageCallback(Consumer<String> callback) { this.onMessageCallback = callback; }
    public void setOnOpenCallback(Runnable callback) { this.onOpenCallback = callback; }
    public void setOnCloseCallback(Runnable callback) { this.onCloseCallback = callback; }
    public boolean isConnected() { return session != null && session.isOpen(); }
}
