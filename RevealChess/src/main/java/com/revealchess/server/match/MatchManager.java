package com.revealchess.server.match;

import java.io.File;
import java.util.Map;
import java.util.Queue;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

import com.revealchess.common.util.ConfigUtil;
import com.revealchess.server.core.GameRoom;

/**
 * 匹配管理器
 * 管理玩家匹配队列和游戏房间，采用 FIFO 匹配算法
 * 支持匹配超时检测（默认30秒无对手则超时）
 * 超时时间从 application.properties 的 game.match.timeout.ms 读取
 */
public class MatchManager {

    private static final long MATCH_TIMEOUT_MS = ConfigUtil.getInt("game.match.timeout.ms", 30_000); // 默认30秒
    private final Queue<String> matchQueue = new ConcurrentLinkedQueue<>();
    private final Map<String, GameRoom> rooms = new ConcurrentHashMap<>();
    private final Map<String, String> playerRooms = new ConcurrentHashMap<>();
    private final Map<String, Timer> matchTimers = new ConcurrentHashMap<>();
    private final AtomicInteger roomCounter;
    private MatchCallback callback;
    private MatchTimeoutCallback timeoutCallback;

    /** 匹配成功回调接口 */
    public interface MatchCallback {
        void onMatchSuccess(GameRoom room, String player1, String player2);
    }

    /** 匹配超时回调接口 */
    public interface MatchTimeoutCallback {
        void onMatchTimeout(String playerId);
    }

    public MatchManager() {
        // 初始化房间计数器，基于已有记录文件确定起始值
        // 避免服务器重启后房间ID重复
        int maxRoomId = 0;
        File recordsDir = new File("records");
        if (recordsDir.exists() && recordsDir.isDirectory()) {
            File[] files = recordsDir.listFiles((dir, name) -> name.startsWith("room_") && name.endsWith(".json"));
            if (files != null) {
                for (File f : files) {
                    String name = f.getName();
                    try {
                        String numStr = name.substring(5, name.length() - 5); // "room_" (5) + number + ".json" (5)
                        int num = Integer.parseInt(numStr);
                        if (num > maxRoomId) {
                            maxRoomId = num;
                        }
                    } catch (NumberFormatException e) {
                        // 忽略格式不匹配的文件名
                    }
                }
            }
        }
        this.roomCounter = new AtomicInteger(maxRoomId);
    }

    public void setCallback(MatchCallback callback) {
        this.callback = callback;
    }

    public void setTimeoutCallback(MatchTimeoutCallback callback) {
        this.timeoutCallback = callback;
    }

    /**
     * 请求匹配
     * 队列中有等待玩家则立即匹配，否则加入等待队列并启动超时计时器
     */
    public synchronized boolean requestMatch(String playerId) {
        if (playerRooms.containsKey(playerId)) return false;

        String waitingPlayer = matchQueue.poll();
        if (waitingPlayer != null) {
            // 取消等待玩家的超时计时器
            cancelMatchTimer(waitingPlayer);
            // 取消当前玩家的超时计时器（如果有）
            cancelMatchTimer(playerId);

            String roomId = "room_" + roomCounter.incrementAndGet();
            GameRoom room = new GameRoom(roomId, waitingPlayer, playerId);
            rooms.put(roomId, room);
            playerRooms.put(waitingPlayer, roomId);
            playerRooms.put(playerId, roomId);
            if (callback != null) callback.onMatchSuccess(room, waitingPlayer, playerId);
            return true;
        } else {
            matchQueue.offer(playerId);
            // 启动匹配超时计时器
            startMatchTimer(playerId);
            return false;
        }
    }

    /** 启动匹配超时计时器 */
    private void startMatchTimer(String playerId) {
        cancelMatchTimer(playerId);
        Timer timer = new Timer("MatchTimer-" + playerId, true);
        timer.schedule(new TimerTask() {
            @Override
            public void run() {
                // 如果玩家还在队列中，触发超时
                if (matchQueue.remove(playerId)) {
                    matchTimers.remove(playerId);
                    if (timeoutCallback != null) {
                        timeoutCallback.onMatchTimeout(playerId);
                    }
                }
            }
        }, MATCH_TIMEOUT_MS);
        matchTimers.put(playerId, timer);
    }

    /** 取消匹配超时计时器 */
    private void cancelMatchTimer(String playerId) {
        Timer old = matchTimers.remove(playerId);
        if (old != null) {
            old.cancel();
        }
    }

    /** 取消匹配 */
    public boolean cancelMatch(String playerId) {
        cancelMatchTimer(playerId);
        return matchQueue.remove(playerId);
    }

    public GameRoom getRoom(String roomId) { return rooms.get(roomId); }

    public GameRoom getPlayerRoom(String playerId) {
        String roomId = playerRooms.get(playerId);
        return roomId == null ? null : rooms.get(roomId);
    }

    /** 移除玩家（断开连接时调用） */
    public void removePlayer(String playerId) {
        cancelMatchTimer(playerId);
        matchQueue.remove(playerId);
        String roomId = playerRooms.remove(playerId);
        if (roomId != null) {
            GameRoom room = rooms.get(roomId);
            if (room != null) {
                String opponentId = room.getOpponentId(playerId);
                if (opponentId != null) playerRooms.remove(opponentId);
                rooms.remove(roomId);
            }
        }
    }

    public int getQueueSize() { return matchQueue.size(); }
    public int getRoomCount() { return rooms.size(); }
}
