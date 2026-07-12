package com.revealchess.server.timer;

import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.ConcurrentHashMap;

import com.revealchess.common.util.ConfigUtil;

/**
 * 计时器管理器
 * 每步倒计时，超时触发判负
 * 超时时间从 application.properties 的 game.move.timeout.ms 读取，默认 60 秒
 */
public class TimerManager {

    private static final long TIMEOUT_MS = ConfigUtil.getInt("game.move.timeout.ms", 60_000); // 默认60秒
    private final Map<String, Timer> timers = new ConcurrentHashMap<>();
    private TimeoutCallback callback;

    public interface TimeoutCallback {
        void onTimeout(String roomId, String playerId);
    }

    public void setCallback(TimeoutCallback callback) {
        this.callback = callback;
    }

    /**
     * 开始计时（为指定房间的当前走子方启动计时器）
     * @param roomId 房间ID
     * @param playerId 当前走子方玩家ID
     */
    public void startTimer(String roomId, String playerId) {
        cancelTimer(roomId);
        Timer timer = new Timer("Timer-" + roomId, true);
        timer.schedule(new TimerTask() {
            @Override
            public void run() {
                if (callback != null) {
                    callback.onTimeout(roomId, playerId);
                }
                timers.remove(roomId);
            }
        }, TIMEOUT_MS);
        timers.put(roomId, timer);
    }

    /** 取消计时 */
    public void cancelTimer(String roomId) {
        Timer old = timers.remove(roomId);
        if (old != null) {
            old.cancel();
        }
    }

    /** 获取剩余时间（毫秒） */
    public long getRemainingTime(String roomId) {
        // 简化实现：返回固定值
        return TIMEOUT_MS;
    }
}
