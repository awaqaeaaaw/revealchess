package com.revealchess.client.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JPanel;

import com.revealchess.common.model.Board;
import com.revealchess.common.model.Piece;

/**
 * 棋盘绘制面板（Swing 版）
 * 绘制 10x9 揭棋棋盘，支持鼠标交互
 */
public class ChessBoardPanel extends JPanel {

    // 棋盘尺寸
    private static final int BOARD_WIDTH = 560;
    private static final int BOARD_HEIGHT = 660;
    private static final int MARGIN = 40;
    private static final int CELL_SIZE = 55;
    private static final int PIECE_SIZE = 45;

    // 颜色定义
    private static final Color BOARD_COLOR = new Color(222, 184, 135);  // 木纹色
    private static final Color BOARD_BORDER = new Color(139, 90, 43);   // 深木色边框
    private static final Color LINE_COLOR = new Color(80, 40, 20);      // 线条色
    private static final Color RED_PIECE = new Color(200, 30, 30);
    private static final Color BLACK_PIECE = new Color(30, 30, 30);
    private static final Color HIDDEN_PIECE = new Color(100, 180, 100);
    private static final Color SELECTED_COLOR = new Color(255, 215, 0, 180);
    private static final Color MOVE_HINT_COLOR = new Color(0, 200, 0, 150);
    private static final Color CAPTURE_HINT_COLOR = new Color(255, 0, 0, 150);

    private Board board;
    private String selectedCoord;
    private List<String> validMoves;
    private boolean myTurn;
    private boolean isRedSide;

    private OnCellClickListener listener;

    public ChessBoardPanel() {
        setPreferredSize(new Dimension(BOARD_WIDTH, BOARD_HEIGHT));
        setBackground(new Color(200, 180, 150));
        validMoves = new ArrayList<>();

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                handleClick(e.getX(), e.getY());
            }
        });
    }

    public void setBoard(Board board) {
        this.board = board;
        repaint();
    }

    public void setMyTurn(boolean myTurn) {
        this.myTurn = myTurn;
    }

    public void setRedSide(boolean redSide) {
        this.isRedSide = redSide;
    }

    public void setSelectedCoord(String coord) {
        this.selectedCoord = coord;
    }

    public void setValidMoves(List<String> moves) {
        this.validMoves = moves;
    }

    public void setOnCellClickListener(OnCellClickListener listener) {
        this.listener = listener;
    }

    /** 坐标转像素位置 */
    private int[] coordToPixel(int col, int row) {
        int x = MARGIN + col * CELL_SIZE;
        int y = isRedSide ? MARGIN + (9 - row) * CELL_SIZE : MARGIN + row * CELL_SIZE;
        return new int[]{x, y};
    }

    /** 像素位置转坐标 */
    private String pixelToCoord(int px, int py) {
        for (int col = 0; col < 9; col++) {
            for (int row = 0; row < 10; row++) {
                int[] pos = coordToPixel(col, row);
                int dx = px - pos[0];
                int dy = py - pos[1];
                if (dx * dx + dy * dy <= (CELL_SIZE / 2) * (CELL_SIZE / 2)) {
                    return Board.getCoord(col, row);
                }
            }
        }
        return null;
    }

    private void handleClick(int px, int py) {
        if (!myTurn || board == null) return;
        String coord = pixelToCoord(px, py);
        if (coord != null && listener != null) {
            listener.onCellClick(coord);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        drawBoard(g2d);
        drawPieces(g2d);
        drawSelection(g2d);
        drawMoveHints(g2d);
    }

    /** 绘制棋盘 */
    private void drawBoard(Graphics2D g2d) {
        // 背景
        g2d.setColor(BOARD_COLOR);
        g2d.fillRect(MARGIN - 20, MARGIN - 20,
                CELL_SIZE * 8 + 40, CELL_SIZE * 9 + 40);

        // 外边框
        g2d.setColor(BOARD_BORDER);
        g2d.setStroke(new BasicStroke(3));
        g2d.drawRect(MARGIN - 20, MARGIN - 20,
                CELL_SIZE * 8 + 40, CELL_SIZE * 9 + 40);

        // 绘制网格线
        g2d.setColor(LINE_COLOR);
        g2d.setStroke(new BasicStroke(1.5f));

        // 横线
        for (int row = 0; row <= 9; row++) {
            int[] start = coordToPixel(0, row);
            int[] end = coordToPixel(8, row);
            g2d.drawLine(start[0], start[1], end[0], end[1]);
        }

        // 竖线（上半部分）
        for (int col = 0; col <= 8; col++) {
            int[] top = coordToPixel(col, 0);
            int[] bottom = coordToPixel(col, 4);
            g2d.drawLine(top[0], top[1], bottom[0], bottom[1]);
        }

        // 竖线（下半部分）
        for (int col = 0; col <= 8; col++) {
            int[] top = coordToPixel(col, 5);
            int[] bottom = coordToPixel(col, 9);
            g2d.drawLine(top[0], top[1], bottom[0], bottom[1]);
        }

        // 九宫格斜线（上方）
        int[] palace1 = coordToPixel(3, 0);
        int[] palace2 = coordToPixel(5, 2);
        g2d.drawLine(palace1[0], palace1[1], palace2[0], palace2[1]);
        int[] palace3 = coordToPixel(5, 0);
        int[] palace4 = coordToPixel(3, 2);
        g2d.drawLine(palace3[0], palace3[1], palace4[0], palace4[1]);

        // 九宫格斜线（下方）
        int[] palace5 = coordToPixel(3, 7);
        int[] palace6 = coordToPixel(5, 9);
        g2d.drawLine(palace5[0], palace5[1], palace6[0], palace6[1]);
        int[] palace7 = coordToPixel(5, 7);
        int[] palace8 = coordToPixel(3, 9);
        g2d.drawLine(palace7[0], palace7[1], palace8[0], palace8[1]);

        // 河道文字
        g2d.setFont(new Font("楷体", Font.BOLD, 28));
        g2d.setColor(new Color(100, 60, 30));
        FontMetrics fm = g2d.getFontMetrics();
        String text1 = "楚 河";
        String text2 = "汉 界";
        int[] riverY1 = coordToPixel(0, 4);
        int[] riverY2 = coordToPixel(0, 5);
        int riverCenterY = (riverY1[1] + riverY2[1]) / 2;
        int textWidth = fm.stringWidth(text1);
        g2d.drawString(text1, (BOARD_WIDTH - textWidth) / 2 - 40, riverCenterY + 10);
        g2d.drawString(text2, (BOARD_WIDTH - textWidth) / 2 + 40, riverCenterY + 10);
    }

    /** 绘制棋子 */
    private void drawPieces(Graphics2D g2d) {
        if (board == null) return;

        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                Piece piece = board.getPiece(col, row);
                if (piece == null) continue;

                int[] pos = coordToPixel(col, row);
                drawPiece(g2d, piece, pos[0], pos[1]);
            }
        }
    }

    /** 绘制单个棋子 */
    private void drawPiece(Graphics2D g2d, Piece piece, int x, int y) {
        int size = PIECE_SIZE;

        // 棋子阴影
        g2d.setColor(new Color(0, 0, 0, 60));
        g2d.fillOval(x - size / 2 + 3, y - size / 2 + 3, size, size);

        // 棋子底色
        Color baseColor;
        if (!piece.isVisible()) {
            baseColor = HIDDEN_PIECE;
        } else if (piece.getColor() == com.revealchess.common.model.Color.RED) {
            baseColor = RED_PIECE;
        } else {
            baseColor = BLACK_PIECE;
        }

        // 渐变填充
        RadialGradientPaint gradient = new RadialGradientPaint(
                new Point2D.Float(x - size / 4f, y - size / 4f), size / 2f,
                new float[]{0f, 0.7f, 1f},
                new Color[]{brighter(baseColor, 0.4f), baseColor, darker(baseColor, 0.3f)});
        g2d.setPaint(gradient);
        g2d.fillOval(x - size / 2, y - size / 2, size, size);

        // 边框
        g2d.setStroke(new BasicStroke(2));
        g2d.setColor(new Color(0, 0, 0, 100));
        g2d.drawOval(x - size / 2, y - size / 2, size, size);

        // 内圈
        g2d.setStroke(new BasicStroke(1));
        g2d.setColor(new Color(255, 255, 255, 80));
        g2d.drawOval(x - size / 2 + 3, y - size / 2 + 3, size - 6, size - 6);

        // 文字
        g2d.setFont(new Font("楷体", Font.BOLD, 22));
        g2d.setColor(Color.WHITE);
        FontMetrics fm = g2d.getFontMetrics();

        String text;
        if (!piece.isVisible()) {
            text = "?";
        } else {
            text = getPieceDisplayChar(piece);
        }

        int textX = x - fm.stringWidth(text) / 2;
        int textY = y + fm.getAscent() / 3;
        g2d.drawString(text, textX, textY);
    }

    /** 获取棋子显示字符 */
    private String getPieceDisplayChar(Piece piece) {
        if (piece.getColor() == com.revealchess.common.model.Color.RED) {
            switch (piece.getType()) {
                case KING: return "帅";
                case ROOK: return "车";
                case KNIGHT: return "马";
                case CANNON: return "炮";
                case PAWN: return "兵";
                case GUARD: return "仕";
                case BISHOP: return "相";
                default: return "?";
            }
        } else {
            switch (piece.getType()) {
                case KING: return "将";
                case ROOK: return "車";
                case KNIGHT: return "馬";
                case CANNON: return "砲";
                case PAWN: return "卒";
                case GUARD: return "士";
                case BISHOP: return "象";
                default: return "?";
            }
        }
    }

    /** 绘制选中高亮 */
    private void drawSelection(Graphics2D g2d) {
        if (selectedCoord == null) return;
        int[] pos = Board.parseCoord(selectedCoord);
        int[] pixel = coordToPixel(pos[0], pos[1]);

        g2d.setColor(SELECTED_COLOR);
        g2d.setStroke(new BasicStroke(3));
        g2d.drawOval(pixel[0] - PIECE_SIZE / 2 - 3,
                pixel[1] - PIECE_SIZE / 2 - 3,
                PIECE_SIZE + 6, PIECE_SIZE + 6);
    }

    /** 绘制可移动位置提示 */
    private void drawMoveHints(Graphics2D g2d) {
        if (validMoves == null) return;

        for (String move : validMoves) {
            int[] pos = Board.parseCoord(move);
            int[] pixel = coordToPixel(pos[0], pos[1]);

            boolean isCapture = board != null && board.hasPiece(pos[0], pos[1]);

            if (isCapture) {
                // 吃子提示 - 红色圆圈
                g2d.setColor(CAPTURE_HINT_COLOR);
                g2d.setStroke(new BasicStroke(3));
                g2d.drawOval(pixel[0] - PIECE_SIZE / 2 - 3,
                        pixel[1] - PIECE_SIZE / 2 - 3,
                        PIECE_SIZE + 6, PIECE_SIZE + 6);
            } else {
                // 移动提示 - 绿色圆点
                g2d.setColor(MOVE_HINT_COLOR);
                g2d.fillOval(pixel[0] - 8, pixel[1] - 8, 16, 16);
            }
        }
    }

    private Color brighter(Color c, float factor) {
        int r = Math.min(255, (int) (c.getRed() + (255 - c.getRed()) * factor));
        int g = Math.min(255, (int) (c.getGreen() + (255 - c.getGreen()) * factor));
        int b = Math.min(255, (int) (c.getBlue() + (255 - c.getBlue()) * factor));
        return new Color(r, g, b);
    }

    private Color darker(Color c, float factor) {
        int r = Math.max(0, (int) (c.getRed() * (1 - factor)));
        int g = Math.max(0, (int) (c.getGreen() * (1 - factor)));
        int b = Math.max(0, (int) (c.getBlue() * (1 - factor)));
        return new Color(r, g, b);
    }

    public interface OnCellClickListener {
        void onCellClick(String coord);
    }
}
