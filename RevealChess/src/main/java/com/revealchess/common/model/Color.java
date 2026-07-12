package com.revealchess.common.model;

/**
 * 棋子颜色：红方或黑方
 */
public enum Color {
    RED("红方"),
    BLACK("黑方");

    private final String displayName;

    Color(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** 获取对方颜色 */
    public Color opponent() {
        return this == RED ? BLACK : RED;
    }
}
