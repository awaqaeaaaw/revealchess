package com.revealchess.common.model;

/**
 * 棋子类
 * 每个棋子有颜色、类型和是否可见三个属性
 * 揭棋中未翻开的棋子 visible = false
 */
public class Piece {

    private Color color;
    private PieceType type;
    private boolean visible;

    public Piece() {}

    public Piece(Color color, PieceType type, boolean visible) {
        this.color = color;
        this.type = type;
        this.visible = visible;
    }

    public Color getColor() { return color; }
    public void setColor(Color color) { this.color = color; }
    public PieceType getType() { return type; }
    public void setType(PieceType type) { this.type = type; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }

    /** 翻子：设置真实类型并标记为可见 */
    public void flip(PieceType realType) {
        this.type = realType;
        this.visible = true;
    }

    /** 获取显示名称 */
    public String getDisplayName() {
        if (!visible) return "?" + color.getDisplayName().charAt(0);
        String prefix = color == Color.RED ? "红" : "黑";
        return prefix + type.getDisplayName();
    }

    public Piece clone() {
        return new Piece(this.color, this.type, this.visible);
    }

    @Override
    public String toString() {
        return "Piece{color=" + color + ", type=" + type + ", visible=" + visible + "}";
    }
}
