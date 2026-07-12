package com.revealchess.server.websocket;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.revealchess.common.model.Board;
import com.revealchess.common.model.Color;
import com.revealchess.common.model.Piece;
import com.revealchess.common.util.ConfigUtil;
import com.revealchess.common.util.JsonUtil;
import com.revealchess.server.core.GameRoom;
import com.revealchess.server.match.MatchManager;

import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

/**
 * WebSocket 消息处理器
 * 使用 JSR 356 注解方式，处理匹配、走棋、认输等游戏消息
 * 严格遵循设计文档定义的通信协议
 */
@ServerEndpoint("/game")
public class GameWebSocketHandler {

    private static MatchManager matchManager;
    private static final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private static final Map<String, String> sessionPlayers = new ConcurrentHashMap<>();
    private static final Map<String, String> playerNicknames = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> playerReady = new ConcurrentHashMap<>();
    private static final java.util.Set<String> gameStarted = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void setMatchManager(MatchManager mm) {
        matchManager = mm;
        matchManager.setCallback((room, player1, player2) -> {
            // 设置计时器回调
            room.getTimerManager().setCallback((roomId, playerId) -> {
                GameRoom timeoutRoom = matchManager.getRoom(roomId);
                if (timeoutRoom != null) {
                    timeoutRoom.handleTimeout(playerId);
                    Color loserColor = timeoutRoom.getPlayerColor(playerId);
                    Color winnerColor = loserColor.opponent();
                    String winnerId = timeoutRoom.getPlayerId(winnerColor);
                    JsonObject timeoutMsg = JsonUtil.createMessage("timeout");
                    timeoutMsg.addProperty("loserId", playerId);
                    timeoutMsg.addProperty("winnerId", winnerId);
                    timeoutMsg.addProperty("reason", "超时");
                    broadcastToRoomStatic(timeoutRoom, timeoutMsg.toString());
                }
            });
            sendMatchSuccess(room, player1, player2);
        });

        // 设置匹配超时回调
        mm.setTimeoutCallback(playerId -> {
            Session session = sessions.get(playerId);
            if (session != null && session.isOpen()) {
                JsonObject error = JsonUtil.createMessage("error");
                error.addProperty("code", 3002);
                error.addProperty("message", "匹配超时，未找到合适的对手");
                sendMessage(session, error.toString());
            }
            // 清理玩家数据
            playerNicknames.remove(playerId);
            sessionPlayers.values().remove(playerId);
        });
    }

    @OnOpen
    public void onOpen(Session session, EndpointConfig config) {
        System.out.println("============================================");
        System.out.println("新连接: " + session.getId());
        System.out.println("============================================");
    }

    @OnMessage
    public void onMessage(String message, Session session) {
        try {
            JsonObject json = JsonUtil.parse(message);
            String type = json.get("messageType").getAsString();
            switch (type) {
                case "startMatch": handleStartMatch(session, json); break;
                case "cancelMatch": handleCancelMatch(session); break;
                case "move": handleMove(session, json); break;
                case "Resign": handleResign(session); break;
                case "Ready": handleReady(session); break;
                case "ping": handlePing(session, json); break;
                default: sendError(session, 4001, "未知消息类型: " + type);
            }
        } catch (Exception e) {
            System.err.println("❌ JSON格式错误: " + e.getMessage());
            System.err.println("   原始消息: " + message);
            sendError(session, 4001, "消息处理失败: " + e.getMessage());
        }
    }

    @OnClose
    public void onClose(Session session, CloseReason reason) {
        String playerId = sessionPlayers.remove(session.getId());
        if (playerId != null) {
            matchManager.removePlayer(playerId);
            sessions.remove(playerId);
            playerNicknames.remove(playerId);
            playerReady.remove(playerId);
            System.out.println("玩家断开连接: " + playerId);
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        System.err.println("WebSocket 错误: " + error.getMessage());
    }

    // ========== 消息处理 ==========

    /** 处理 startMatch - 开始匹配 */
    private void handleStartMatch(Session session, JsonObject json) {
        String playerId = session.getId();
        String nickname = json.has("nickname") ? json.get("nickname").getAsString() : playerId;
        sessionPlayers.put(session.getId(), playerId);
        sessions.put(playerId, session);
        playerNicknames.put(playerId, nickname);

        if (matchManager.requestMatch(playerId)) {
            System.out.println("玩家匹配成功: " + nickname);
        } else {
            // 等待中，不发消息（客户端保持等待界面）
        }
    }

    /** 处理 cancelMatch - 取消匹配 */
    private void handleCancelMatch(Session session) {
        String playerId = sessionPlayers.get(session.getId());
        if (playerId != null) {
            matchManager.cancelMatch(playerId);
        }
    }

    /** 处理 Ready - 准备就绪 */
    private synchronized void handleReady(Session session) {
        String playerId = sessionPlayers.get(session.getId());
        if (playerId == null) { sendError(session, 3001, "未找到玩家信息"); return; }

        GameRoom room = matchManager.getPlayerRoom(playerId);
        if (room == null) { sendError(session, 3001, "未找到游戏房间"); return; }

        playerReady.put(playerId, true);

        // 通知对手
        String opponentId = room.getOpponentId(playerId);
        JsonObject roomInfo = JsonUtil.createMessage("roomInfo");
        roomInfo.addProperty("opponentReady", true);
        sendMessage(sessions.get(opponentId), roomInfo.toString());

        // 检查双方是否都准备好了
        String redId = room.getRedPlayerId();
        String blackId = room.getBlackPlayerId();
        if (playerReady.getOrDefault(redId, false) && playerReady.getOrDefault(blackId, false)) {
            // 防止重复调用 sendGameStart（并发场景下双方几乎同时发 Ready）
            if (!gameStarted.contains(room.getRoomId())) {
                gameStarted.add(room.getRoomId());
                sendGameStart(room);
            }
        }
    }

    /** 发送 gameStart - 游戏开始 */
    private void sendGameStart(GameRoom room) {
        String redId = room.getRedPlayerId();
        String blackId = room.getBlackPlayerId();
        String redNick = playerNicknames.getOrDefault(redId, redId);
        String blackNick = playerNicknames.getOrDefault(blackId, blackId);

        // 构建初始棋盘数据
        JsonArray initialBoard = buildInitialBoard(room.getBoard());

        // 发给红方
        JsonObject msgRed = JsonUtil.createMessage("gameStart");
        msgRed.addProperty("roomId", room.getRoomId());
        msgRed.addProperty("redPlayerId", redNick);
        msgRed.addProperty("blackPlayerId", blackNick);
        msgRed.addProperty("yourColor", "RED");
        msgRed.addProperty("firstHand", redNick);
        msgRed.add("initialBoard", initialBoard);
        sendMessage(sessions.get(redId), msgRed.toString());

        // 发给黑方
        JsonObject msgBlack = JsonUtil.createMessage("gameStart");
        msgBlack.addProperty("roomId", room.getRoomId());
        msgBlack.addProperty("redPlayerId", redNick);
        msgBlack.addProperty("blackPlayerId", blackNick);
        msgBlack.addProperty("yourColor", "BLACK");
        msgBlack.addProperty("firstHand", redNick);
        msgBlack.add("initialBoard", initialBoard);
        sendMessage(sessions.get(blackId), msgBlack.toString());
    }

    /** 构建初始棋盘数据（设计文档格式） */
    private JsonArray buildInitialBoard(Board board) {
        JsonArray boardArray = new JsonArray();
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                Piece piece = board.getPiece(col, row);
                if (piece != null) {
                    JsonObject cell = new JsonObject();
                    cell.addProperty("x", col);
                    cell.addProperty("y", row);
                    cell.addProperty("color", piece.getColor().name());
                    cell.addProperty("visible", piece.isVisible());
                    if (piece.isVisible()) {
                        cell.addProperty("type", piece.getType().getCode());
                    }
                    boardArray.add(cell);
                }
            }
        }
        return boardArray;
    }

    /** 处理 move - 走子 */
    private void handleMove(Session session, JsonObject json) {
        String playerId = sessionPlayers.get(session.getId());
        if (playerId == null) { sendError(session, 3001, "未找到玩家信息"); return; }

        GameRoom room = matchManager.getPlayerRoom(playerId);
        if (room == null) { sendError(session, 3001, "未找到游戏房间"); return; }

        String nickname = playerNicknames.getOrDefault(playerId, playerId);

        // 设计文档：走子使用 fromX/fromY/toX/toY/isFlip
        int fromX = json.get("fromX").getAsInt();
        int fromY = json.get("fromY").getAsInt();
        int toX = json.get("toX").getAsInt();
        int toY = json.get("toY").getAsInt();
        boolean isFlip = json.get("isFlip").getAsBoolean();

        String source = Board.getCoord(fromX, fromY);
        String destination = isFlip ? source : Board.getCoord(toX, toY);

        System.out.println("[" + room.getRoomId() + "] " + nickname + " 走子: " + source + " -> " + destination + (isFlip ? " (翻子)" : ""));

        GameRoom.MoveResult result = room.makeMove(playerId, source, destination);

            if (result.isSuccess()) {
                System.out.println("[" + room.getRoomId() + "] ✅ 走子成功" +
                    (result.getFlipType() != null ? ", 翻出: " + result.getFlipType() : ""));

                // 构建 moveResult 消息（设计文档格式）
                JsonObject moveResult = JsonUtil.createMessage("moveResult");
                moveResult.addProperty("success", true);
                moveResult.addProperty("valid", true);

                // move 对象
                JsonObject moveObj = new JsonObject();
                moveObj.addProperty("source", source);
                moveObj.addProperty("destination", destination);
                if (result.getFlipType() != null) {
                    moveObj.addProperty("type", result.getFlipType());
                }
                moveObj.addProperty("timestamp", System.currentTimeMillis());
                moveResult.add("move", moveObj);

                if (result.getFlipType() != null) {
                    moveResult.addProperty("flipResult", result.getFlipType());
                }

                // 添加剩余时间（毫秒），供客户端显示倒计时
                moveResult.addProperty("remainingTime", ConfigUtil.getInt("game.move.timeout.ms", 60_000));

            // 检查游戏是否结束
            if (room.getStatus() != GameRoom.GameStatus.PLAYING) {
                String winner = room.getStatus() == GameRoom.GameStatus.RED_WIN ? "RED" :
                                room.getStatus() == GameRoom.GameStatus.BLACK_WIN ? "BLACK" : null;
                String reason = result.getMessage().contains("将死") ? "checkmate" :
                                result.getMessage().contains("吃将") ? "checkmate" :
                                result.getMessage().contains("和棋") ? "draw" : "unknown";

                System.out.println("[" + room.getRoomId() + "] 🏁 游戏结束! winner=" + winner + ", reason=" + reason);

                // 先广播 moveResult
                broadcastToRoom(room, moveResult.toString());

                // 再广播 gameOver
                JsonObject gameOver = JsonUtil.createMessage("gameOver");
                if (winner != null) {
                    gameOver.addProperty("winner", winner);
                    String winnerId = room.getPlayerId(Color.valueOf(winner));
                    gameOver.addProperty("winnerId", winnerId);
                }
                gameOver.addProperty("reason", reason);
                broadcastToRoom(room, gameOver.toString());
            } else {
                // 正常走子，广播 moveResult
                broadcastToRoom(room, moveResult.toString());
            }
        } else {
            // 非法走子，只回给走子方
            System.out.println("[" + room.getRoomId() + "] ❌ 走子失败: " + result.getMessage());
            JsonObject moveResult = JsonUtil.createMessage("moveResult");
            moveResult.addProperty("success", false);
            moveResult.addProperty("valid", false);
            moveResult.addProperty("message", result.getMessage());
            sendMessage(session, moveResult.toString());
        }
    }

    /** 处理 Resign - 认输 */
    private void handleResign(Session session) {
        String playerId = sessionPlayers.get(session.getId());
        if (playerId == null) { sendError(session, 3001, "未找到玩家信息"); return; }

        GameRoom room = matchManager.getPlayerRoom(playerId);
        if (room == null) { sendError(session, 3001, "未找到游戏房间"); return; }

        room.handleResign(playerId);

        Color winnerColor = room.getStatus() == GameRoom.GameStatus.RED_WIN ? Color.RED : Color.BLACK;
        String winnerId = room.getPlayerId(winnerColor);

        JsonObject gameOver = JsonUtil.createMessage("gameOver");
        gameOver.addProperty("winner", winnerColor.name());
        gameOver.addProperty("winnerId", winnerId);
        gameOver.addProperty("reason", "resign");
        broadcastToRoom(room, gameOver.toString());
    }

    /** 处理 ping - 心跳检测 */
    private void handlePing(Session session, JsonObject json) {
        System.out.println("收到 ping: " + (json.has("timestamp") ? json.get("timestamp").getAsLong() : "无时间戳"));
        JsonObject pong = JsonUtil.createMessage("pong");
        if (json.has("timestamp")) {
            pong.addProperty("timestamp", json.get("timestamp").getAsLong());
        }
        sendMessage(session, pong.toString());
        System.out.println("回复 pong");
    }

    // ========== 匹配成功 ==========

    private static void sendMatchSuccess(GameRoom room, String player1, String player2) {
        String nick1 = playerNicknames.getOrDefault(player1, player1);
        String nick2 = playerNicknames.getOrDefault(player2, player2);

        JsonObject msg1 = JsonUtil.createMessage("matchSuccess");
        msg1.addProperty("roomId", room.getRoomId());
        msg1.addProperty("opponentId", player2);
        msg1.addProperty("opponentNickname", nick2);
        sendMessage(sessions.get(player1), msg1.toString());

        JsonObject msg2 = JsonUtil.createMessage("matchSuccess");
        msg2.addProperty("roomId", room.getRoomId());
        msg2.addProperty("opponentId", player1);
        msg2.addProperty("opponentNickname", nick1);
        sendMessage(sessions.get(player2), msg2.toString());
    }

    // ========== 工具方法 ==========

    private void broadcastToRoom(GameRoom room, String message) {
        sendMessage(sessions.get(room.getRedPlayerId()), message);
        sendMessage(sessions.get(room.getBlackPlayerId()), message);
    }

    private static void broadcastToRoomStatic(GameRoom room, String message) {
        sendMessage(sessions.get(room.getRedPlayerId()), message);
        sendMessage(sessions.get(room.getBlackPlayerId()), message);
    }

    private static void sendMessage(Session session, String message) {
        if (session != null && session.isOpen()) {
            try { session.getBasicRemote().sendText(message); }
            catch (IOException e) { System.err.println("发送消息失败: " + e.getMessage()); }
        }
    }

    private void sendError(Session session, int code, String errorMessage) {
        JsonObject error = JsonUtil.createMessage("error");
        error.addProperty("code", code);
        error.addProperty("message", errorMessage);
        sendMessage(session, error.toString());
    }
}
