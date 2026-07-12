package com.revealchess.common.model;

/**
 * 棋子类型枚举
 */
public enum PieceType {
    KING(0, "将/帅"),
    ROOK(1, "车"),
    KNIGHT(2, "马"),
    CANNON(3, "炮"),
    PAWN(4, "兵/卒"),
    GUARD(5, "士/仕"),
    BISHOP(6, "象/相");

    private final int code;
    private final String displayName;

    PieceType(int code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public int getCode() { return code; }
    public String getDisplayName() { return displayName; }

    /** 根据数字编码获取棋子类型 */
    public static PieceType fromCode(int code) {
        for (PieceType type : values()) {
            if (type.code == code) return type;
        }
        throw new IllegalArgumentException("未知类型: " + code);
    }
}
