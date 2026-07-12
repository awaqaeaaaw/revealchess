package com.revealchess.common.message;

/**
 * 消息类型枚举
 * 定义客户端和服务器之间通信的消息类型
 * 严格遵循设计文档定义的通信协议
 */
public enum MessageType {

    // ========== 客户端 → 服务器 ==========
    /** 登录 */
    LOGIN("Login"),
    /** 注册 */
    REGISTER("register"),
    /** 开始匹配 */
    START_MATCH("startMatch"),
    /** 取消匹配 */
    CANCEL_MATCH("cancelMatch"),
    /** 请求先手 */
    REQUEST_FIRST_HAND("requestFirstHand"),
    /** 走子 */
    MOVE("move"),
    /** 心跳 */
    PING("ping"),
    /** 认输 */
    RESIGN("Resign"),
    /** 准备就绪 */
    READY("Ready"),

    // ========== 服务器 → 客户端 ==========
    /** 登录结果 */
    LOGIN_RESULT("loginResult"),
    /** 匹配成功 */
    MATCH_SUCCESS("matchSuccess"),
    /** 游戏开始 */
    GAME_START("gameStart"),
    /** 走子结果 */
    MOVE_RESULT("moveResult"),
    /** 超时判负 */
    TIMEOUT("timeout"),
    /** 游戏结束 */
    GAME_OVER("gameOver"),
    /** 心跳回复 */
    PONG("pong"),
    /** 错误信息 */
    ERROR("error"),
    /** 房间状态 */
    ROOM_INFO("roomInfo");

    private final String value;

    MessageType(String value) { this.value = value; }

    public String getValue() { return value; }

    /** 根据字符串获取枚举 */
    public static MessageType fromValue(String value) {
        for (MessageType type : values()) {
            if (type.value.equals(value)) return type;
        }
        throw new IllegalArgumentException("未知消息类型: " + value);
    }
}
