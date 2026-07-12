package com.revealchess.common.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 棋盘类
 * 管理 10x9 的棋盘格子，负责棋子的摆放和坐标转换
 * 
 * 坐标系说明（设计文档）：
 *   行从下到上为 0~9，列从左到右为一~九
 *   先手（红方）在下方（行 0~4），后手（黑方）在上方（行 5~9）
 * 
 * 走子规则：
 *   将/帅明置，其余15枚暗子随机打乱后摆放在己方原始位置上
 */
public class Board {

    public static final int ROWS = 10;
    public static final int COLS = 9;

    private Piece[][] cells;

    // 初始棋子布局（设计文档：行0~4为红方下方，行5~9为黑方上方）
    private static final Map<String, PieceType> INITIAL_LAYOUT = new HashMap<>();

    // 红方初始位置列表（按顺序对应棋子类型）
    private static final String[] RED_POSITIONS = {
        "一0", "二0", "三0", "四0", "五0", "六0", "七0", "八0", "九0",
        "二2", "八2",
        "一3", "三3", "五3", "七3", "九3"
    };

    // 黑方初始位置列表（按顺序对应棋子类型）
    private static final String[] BLACK_POSITIONS = {
        "一9", "二9", "三9", "四9", "五9", "六9", "七9", "八9", "九9",
        "二7", "八7",
        "一6", "三6", "五6", "七6", "九6"
    };

    // 红方棋子类型池（不含将/帅，共15枚）
    private static final List<PieceType> RED_PIECE_POOL = new ArrayList<>();
    // 黑方棋子类型池（不含将/帅，共15枚）
    private static final List<PieceType> BLACK_PIECE_POOL = new ArrayList<>();

    static {
        // 初始化布局映射（用于暗子按初始位置走法）
        INITIAL_LAYOUT.put("一0", PieceType.ROOK);
        INITIAL_LAYOUT.put("二0", PieceType.KNIGHT);
        INITIAL_LAYOUT.put("三0", PieceType.BISHOP);
        INITIAL_LAYOUT.put("四0", PieceType.GUARD);
        INITIAL_LAYOUT.put("五0", PieceType.KING);
        INITIAL_LAYOUT.put("六0", PieceType.GUARD);
        INITIAL_LAYOUT.put("七0", PieceType.BISHOP);
        INITIAL_LAYOUT.put("八0", PieceType.KNIGHT);
        INITIAL_LAYOUT.put("九0", PieceType.ROOK);
        INITIAL_LAYOUT.put("二2", PieceType.CANNON);
        INITIAL_LAYOUT.put("八2", PieceType.CANNON);
        INITIAL_LAYOUT.put("一3", PieceType.PAWN);
        INITIAL_LAYOUT.put("三3", PieceType.PAWN);
        INITIAL_LAYOUT.put("五3", PieceType.PAWN);
        INITIAL_LAYOUT.put("七3", PieceType.PAWN);
        INITIAL_LAYOUT.put("九3", PieceType.PAWN);

        // 黑方（上方，行5~9）
        INITIAL_LAYOUT.put("一9", PieceType.ROOK);
        INITIAL_LAYOUT.put("二9", PieceType.KNIGHT);
        INITIAL_LAYOUT.put("三9", PieceType.BISHOP);
        INITIAL_LAYOUT.put("四9", PieceType.GUARD);
        INITIAL_LAYOUT.put("五9", PieceType.KING);
        INITIAL_LAYOUT.put("六9", PieceType.GUARD);
        INITIAL_LAYOUT.put("七9", PieceType.BISHOP);
        INITIAL_LAYOUT.put("八9", PieceType.KNIGHT);
        INITIAL_LAYOUT.put("九9", PieceType.ROOK);
        INITIAL_LAYOUT.put("二7", PieceType.CANNON);
        INITIAL_LAYOUT.put("八7", PieceType.CANNON);
        INITIAL_LAYOUT.put("一6", PieceType.PAWN);
        INITIAL_LAYOUT.put("三6", PieceType.PAWN);
        INITIAL_LAYOUT.put("五6", PieceType.PAWN);
        INITIAL_LAYOUT.put("七6", PieceType.PAWN);
        INITIAL_LAYOUT.put("九6", PieceType.PAWN);

        // 初始化红方棋子池（走子规则：除将/帅外，其余15枚暗子随机打乱）
        RED_PIECE_POOL.add(PieceType.ROOK);
        RED_PIECE_POOL.add(PieceType.ROOK);
        RED_PIECE_POOL.add(PieceType.KNIGHT);
        RED_PIECE_POOL.add(PieceType.KNIGHT);
        RED_PIECE_POOL.add(PieceType.BISHOP);
        RED_PIECE_POOL.add(PieceType.BISHOP);
        RED_PIECE_POOL.add(PieceType.GUARD);
        RED_PIECE_POOL.add(PieceType.GUARD);
        RED_PIECE_POOL.add(PieceType.CANNON);
        RED_PIECE_POOL.add(PieceType.CANNON);
        for (int i = 0; i < 5; i++) RED_PIECE_POOL.add(PieceType.PAWN);

        // 初始化黑方棋子池
        BLACK_PIECE_POOL.add(PieceType.ROOK);
        BLACK_PIECE_POOL.add(PieceType.ROOK);
        BLACK_PIECE_POOL.add(PieceType.KNIGHT);
        BLACK_PIECE_POOL.add(PieceType.KNIGHT);
        BLACK_PIECE_POOL.add(PieceType.BISHOP);
        BLACK_PIECE_POOL.add(PieceType.BISHOP);
        BLACK_PIECE_POOL.add(PieceType.GUARD);
        BLACK_PIECE_POOL.add(PieceType.GUARD);
        BLACK_PIECE_POOL.add(PieceType.CANNON);
        BLACK_PIECE_POOL.add(PieceType.CANNON);
        for (int i = 0; i < 5; i++) BLACK_PIECE_POOL.add(PieceType.PAWN);
    }

    public Board() {
        this.cells = new Piece[ROWS][COLS];
    }

    /** 初始化棋子（走子规则：将/帅明置，其余15枚暗子随机打乱后摆放） */
    public void initPieces() {
        cells = new Piece[ROWS][COLS];

        // 随机打乱红方和黑方的棋子池
        List<PieceType> redShuffled = new ArrayList<>(RED_PIECE_POOL);
        List<PieceType> blackShuffled = new ArrayList<>(BLACK_PIECE_POOL);
        Collections.shuffle(redShuffled);
        Collections.shuffle(blackShuffled);

        // 摆放红方棋子
        int redIndex = 0;
        for (String pos : RED_POSITIONS) {
            int[] coord = parseCoord(pos);
            int col = coord[0], row = coord[1];
            PieceType type = INITIAL_LAYOUT.get(pos);
            if (type == PieceType.KING) {
                // 将/帅明置
                cells[row][col] = new Piece(Color.RED, PieceType.KING, true);
            } else {
                // 暗子：从随机池中取类型，但初始不可见
                PieceType realType = redShuffled.get(redIndex++);
                cells[row][col] = new Piece(Color.RED, null, false);
            }
        }

        // 摆放黑方棋子
        int blackIndex = 0;
        for (String pos : BLACK_POSITIONS) {
            int[] coord = parseCoord(pos);
            int col = coord[0], row = coord[1];
            PieceType type = INITIAL_LAYOUT.get(pos);
            if (type == PieceType.KING) {
                // 将/帅明置
                cells[row][col] = new Piece(Color.BLACK, PieceType.KING, true);
            } else {
                // 暗子：从随机池中取类型，但初始不可见
                PieceType realType = blackShuffled.get(blackIndex++);
                cells[row][col] = new Piece(Color.BLACK, null, false);
            }
        }
    }


    public Piece getPiece(int x, int y) {
        if (!isValidPosition(x, y)) return null;
        return cells[y][x];
    }

    public void setPiece(int x, int y, Piece piece) {
        if (isValidPosition(x, y)) cells[y][x] = piece;
    }

    public void removePiece(int x, int y) {
        if (isValidPosition(x, y)) cells[y][x] = null;
    }

    public boolean hasPiece(int x, int y) {
        return isValidPosition(x, y) && cells[y][x] != null;
    }

    public boolean isValidPosition(int x, int y) {
        return x >= 0 && x < COLS && y >= 0 && y < ROWS;
    }

    public static PieceType getInitialType(String coord) {
        return INITIAL_LAYOUT.get(coord);
    }

    private static final String COLS_CHARS = "一二三四五六七八九";

    /** 数字坐标转字符串坐标，如 (0,0) -> "一0" */
    public static String getCoord(int col, int row) {
        return String.valueOf(COLS_CHARS.charAt(col)) + row;
    }

    /** 字符串坐标转数字坐标，如 "一0" -> [0,0] */
    public static int[] parseCoord(String coord) {
        return new int[]{COLS_CHARS.indexOf(coord.charAt(0)), Integer.parseInt(coord.substring(1))};
    }

    public Board clone() {
        Board newBoard = new Board();
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                if (cells[row][col] != null) {
                    newBoard.cells[row][col] = cells[row][col].clone();
                }
            }
        }
        return newBoard;
    }

    public Piece[][] getCells() { return cells; }

    /** 打印棋盘（调试用） */
    public void printBoard() {
        System.out.println("   一  二  三  四  五  六  七  八  九");
        for (int row = ROWS - 1; row >= 0; row--) {
            System.out.print(row + " ");
            for (int col = 0; col < COLS; col++) {
                Piece piece = cells[row][col];
                if (piece == null) System.out.print(" . ");
                else if (!piece.isVisible()) System.out.print(" ? ");
                else System.out.print(" " + piece.getType().getCode() + " ");
            }
            System.out.println();
        }
    }
}
