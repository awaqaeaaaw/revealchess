package com.revealchess.server.rule;

import java.util.ArrayList;
import java.util.List;

import com.revealchess.common.model.Board;
import com.revealchess.common.model.Color;
import com.revealchess.common.model.Piece;
import com.revealchess.common.model.PieceType;

/**
 * 规则验证器（静态工具类）
 * 验证走子合法性，包含揭棋特殊规则：
 * - 暗子按初始位置走法
 * - 明子士/象可以过河
 * - 不应将（不自动判胜）
 * - 将军/将死/困毙检测
 */
public class RuleValidator {

    /**
     * 验证走子是否合法
     * @param board 当前棋盘
     * @param fromX 起点列
     * @param fromY 起点行
     * @param toX 终点列
     * @param toY 终点行
     * @param playerColor 走子方颜色
     * @return 合法返回null，非法返回错误描述
     */
    public static String validateMove(Board board, int fromX, int fromY, int toX, int toY, Color playerColor) {
        Piece piece = board.getPiece(fromX, fromY);
        if (piece == null) return "起点没有棋子";
        if (piece.getColor() != playerColor) return "不能走对方的棋子";

        Piece target = board.getPiece(toX, toY);
        if (target != null && target.getColor() == playerColor) return "目标位置有己方棋子";

        // 获取该棋子的合法走法
        List<int[]> validMoves = getValidMoves(board, fromX, fromY);
        boolean isValid = false;
        for (int[] move : validMoves) {
            if (move[0] == toX && move[1] == toY) {
                isValid = true;
                break;
            }
        }
        if (!isValid) return "不合法的走子";

        // 不应将规则：不强制应将，允许走子后己方仍被将军
        // 对方可通过吃掉将帅获胜
        return null; // 合法
    }

    /**
     * 获取某位置棋子的所有合法走法
     * @param board 棋盘
     * @param x 列
     * @param y 行
     * @return 合法目标位置列表 [col, row]
     */
    public static List<int[]> getValidMoves(Board board, int x, int y) {
        List<int[]> moves = new ArrayList<>();
        Piece piece = board.getPiece(x, y);
        if (piece == null) return moves;

        if (!piece.isVisible()) {
            // 暗子：按初始位置走法
            String coord = Board.getCoord(x, y);
            PieceType initialType = Board.getInitialType(coord);
            if (initialType != null) {
                moves = getRawMoves(board, x, y, initialType, piece.getColor());
            }
        } else {
            // 明子：按实际类型走法
            moves = getRawMoves(board, x, y, piece.getType(), piece.getColor());
        }

        // 过滤：不能走到己方棋子位置
        moves.removeIf(m -> {
            Piece p = board.getPiece(m[0], m[1]);
            return p != null && p.getColor() == piece.getColor();
        });

        return moves;
    }

    /**
     * 获取某类型棋子的原始走法（不考虑将军）
     */
    private static List<int[]> getRawMoves(Board board, int x, int y, PieceType type, Color color) {
        switch (type) {
            case KING: return getKingMoves(board, x, y, color);
            case ROOK: return getRookMoves(board, x, y, color);
            case KNIGHT: return getKnightMoves(board, x, y, color);
            case CANNON: return getCannonMoves(board, x, y, color);
            case PAWN: return getPawnMoves(board, x, y, color);
            case GUARD: return getGuardMoves(board, x, y, color);
            case BISHOP: return getBishopMoves(board, x, y, color);
            default: return new ArrayList<>();
        }
    }

    // ========== 各棋子走法 ==========

    /** 将/帅：九宫内上下左右各一格 */
    private static List<int[]> getKingMoves(Board board, int x, int y, Color color) {
        List<int[]> moves = new ArrayList<>();
        int[][] dirs = {{0,1},{0,-1},{1,0},{-1,0}};
        for (int[] d : dirs) {
            int nx = x + d[0], ny = y + d[1];
            if (isInPalace(nx, ny, color)) {
                moves.add(new int[]{nx, ny});
            }
        }
        // 将帅对面（同列无阻挡时可吃对方将帅）
        int kingRow = (color == Color.RED) ? -1 : 10;
        int step = (color == Color.RED) ? 1 : -1;
        int ny = y + step;
        while (ny >= 0 && ny < 10) {
            Piece p = board.getPiece(x, ny);
            if (p != null) {
                if (p.getType() == PieceType.KING && p.getColor() != color) {
                    moves.add(new int[]{x, ny});
                }
                break;
            }
            ny += step;
        }
        return moves;
    }

    /** 车：直线走 */
    private static List<int[]> getRookMoves(Board board, int x, int y, Color color) {
        List<int[]> moves = new ArrayList<>();
        int[][] dirs = {{0,1},{0,-1},{1,0},{-1,0}};
        for (int[] d : dirs) {
            int nx = x + d[0], ny = y + d[1];
            while (nx >= 0 && nx < 9 && ny >= 0 && ny < 10) {
                Piece p = board.getPiece(nx, ny);
                if (p == null) {
                    moves.add(new int[]{nx, ny});
                } else {
                    if (p.getColor() != color) moves.add(new int[]{nx, ny});
                    break;
                }
                nx += d[0];
                ny += d[1];
            }
        }
        return moves;
    }

    /** 马：日字走，蹩马腿 */
    private static List<int[]> getKnightMoves(Board board, int x, int y, Color color) {
        List<int[]> moves = new ArrayList<>();
        int[][] jumps = {{-2,-1},{-2,1},{-1,-2},{-1,2},{1,-2},{1,2},{2,-1},{2,1}};
        int[][] legs = {{-1,0},{-1,0},{0,-1},{0,1},{0,-1},{0,1},{1,0},{1,0}};
        for (int i = 0; i < jumps.length; i++) {
            int nx = x + jumps[i][0], ny = y + jumps[i][1];
            int lx = x + legs[i][0], ly = y + legs[i][1];
            if (nx >= 0 && nx < 9 && ny >= 0 && ny < 10) {
                if (board.getPiece(lx, ly) == null) { // 不蹩马腿
                    moves.add(new int[]{nx, ny});
                }
            }
        }
        return moves;
    }

    /** 炮：直线走，隔子吃 */
    private static List<int[]> getCannonMoves(Board board, int x, int y, Color color) {
        List<int[]> moves = new ArrayList<>();
        int[][] dirs = {{0,1},{0,-1},{1,0},{-1,0}};
        for (int[] d : dirs) {
            int nx = x + d[0], ny = y + d[1];
            boolean hasScreen = false;
            while (nx >= 0 && nx < 9 && ny >= 0 && ny < 10) {
                Piece p = board.getPiece(nx, ny);
                if (!hasScreen) {
                    if (p == null) {
                        moves.add(new int[]{nx, ny});
                    } else {
                        hasScreen = true; // 炮架
                    }
                } else {
                    if (p != null) {
                        if (p.getColor() != color) moves.add(new int[]{nx, ny});
                        break;
                    }
                }
                nx += d[0];
                ny += d[1];
            }
        }
        return moves;
    }

    /** 兵/卒：过河前只能前进，过河后可左右 */
    private static List<int[]> getPawnMoves(Board board, int x, int y, Color color) {
        List<int[]> moves = new ArrayList<>();
        int forward = (color == Color.RED) ? 1 : -1;
        boolean crossed = hasCrossedRiver(y, color);

        // 前进
        int ny = y + forward;
        if (ny >= 0 && ny < 10) moves.add(new int[]{x, ny});

        // 过河后可左右
        if (crossed) {
            if (x > 0) moves.add(new int[]{x - 1, y});
            if (x < 8) moves.add(new int[]{x + 1, y});
        }
        return moves;
    }

    /** 士/仕：斜走一格（明子可过河，暗子不可过河） */
    private static List<int[]> getGuardMoves(Board board, int x, int y, Color color) {
        List<int[]> moves = new ArrayList<>();
        Piece piece = board.getPiece(x, y);
        boolean canCross = piece != null && piece.isVisible();

        int[][] dirs = {{-1,-1},{-1,1},{1,-1},{1,1}};
        for (int[] d : dirs) {
            int nx = x + d[0], ny = y + d[1];
            if (nx >= 0 && nx < 9 && ny >= 0 && ny < 10) {
                if (canCross || isInPalace(nx, ny, color)) {
                    moves.add(new int[]{nx, ny});
                }
            }
        }
        return moves;
    }

    /** 象/相：田字走，塞象眼（明子可过河，暗子不可过河） */
    private static List<int[]> getBishopMoves(Board board, int x, int y, Color color) {
        List<int[]> moves = new ArrayList<>();
        Piece piece = board.getPiece(x, y);
        boolean canCross = piece != null && piece.isVisible();

        int[][] jumps = {{-2,-2},{-2,2},{2,-2},{2,2}};
        int[][] eyes = {{-1,-1},{-1,1},{1,-1},{1,1}};
        for (int i = 0; i < jumps.length; i++) {
            int nx = x + jumps[i][0], ny = y + jumps[i][1];
            int ex = x + eyes[i][0], ey = y + eyes[i][1];
            if (nx >= 0 && nx < 9 && ny >= 0 && ny < 10) {
                if (board.getPiece(ex, ey) == null) { // 不塞象眼
                    if (canCross || isOnOwnSide(ny, color)) {
                        moves.add(new int[]{nx, ny});
                    }
                }
            }
        }
        return moves;
    }

    // ========== 辅助方法 ==========

    /** 判断是否在九宫内 */
    private static boolean isInPalace(int x, int y, Color color) {
        if (x < 3 || x > 5) return false;
        if (color == Color.RED) return y >= 0 && y <= 2;
        else return y >= 7 && y <= 9;
    }

    /** 判断是否在己方半场 */
    private static boolean isOnOwnSide(int y, Color color) {
        return color == Color.RED ? y <= 4 : y >= 5;
    }

    /** 判断是否过河 */
    private static boolean hasCrossedRiver(int y, Color color) {
        return color == Color.RED ? y >= 5 : y <= 4;
    }

    /** 判断某方是否被将军 */
    public static boolean isInCheck(Board board, Color color) {
        int[] kingPos = findKing(board, color);
        if (kingPos == null) return true; // 将帅被吃，视为被将军

        Color opponent = color == Color.RED ? Color.BLACK : Color.RED;
        // 检查对方所有棋子是否能攻击到将帅
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                Piece p = board.getPiece(col, row);
                if (p != null && p.getColor() == opponent) {
                    List<int[]> moves = getValidMoves(board, col, row);
                    for (int[] m : moves) {
                        if (m[0] == kingPos[0] && m[1] == kingPos[1]) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /** 查找将/帅位置 */
    private static int[] findKing(Board board, Color color) {
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                Piece p = board.getPiece(col, row);
                if (p != null && p.getColor() == color && p.getType() == PieceType.KING) {
                    return new int[]{col, row};
                }
            }
        }
        return null;
    }

    /** 判断是否被将死（无合法走法且被将军） */
    public static boolean isCheckmate(Board board, Color color) {
        if (!isInCheck(board, color)) return false;
        return !hasAnyLegalMove(board, color);
    }

    /** 判断是否被困毙（无合法走法且未被将军） */
    public static boolean isStalemate(Board board, Color color) {
        if (isInCheck(board, color)) return false;
        return !hasAnyLegalMove(board, color);
    }

    /** 判断某方是否有任何合法走法 */
    private static boolean hasAnyLegalMove(Board board, Color color) {
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                Piece p = board.getPiece(col, row);
                if (p != null && p.getColor() == color) {
                    List<int[]> moves = getValidMoves(board, col, row);
                    for (int[] m : moves) {
                        // 模拟走子检查是否仍被将军
                        Board clone = board.clone();
                        Piece cp = clone.getPiece(col, row);
                        clone.setPiece(m[0], m[1], cp);
                        clone.removePiece(col, row);
                        if (!isInCheck(clone, color)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
}
