package com.revealchess;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.revealchess.common.model.Board;
import com.revealchess.common.model.Color;
import com.revealchess.common.model.Piece;
import com.revealchess.common.model.PieceType;
import com.revealchess.server.rule.RuleValidator;

/**
 * 规则引擎单元测试
 */
public class RuleValidatorTest {

    private Board board;

    @BeforeEach
    public void setUp() {
        board = new Board();
        board.initPieces();
    }

    // ========== 车走法测试 ==========

    @Test
    public void testRookMoves() {
        // 在空棋盘上放置红车
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 4, new Piece(Color.RED, PieceType.ROOK, true));

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 4);
        // 车在中央，应有 8+8+4+4 = 24 个合法走法（左右各8，上下各4）
        // 实际：左4+右4+上5+下4 = 17（边界限制）
        assertTrue(moves.size() >= 14, "车在中央应有至少14个合法走法，实际: " + moves.size());
    }

    @Test
    public void testRookBlockedByOwnPiece() {
        // 车被己方棋子阻挡
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 4, new Piece(Color.RED, PieceType.ROOK, true));
        testBoard.setPiece(4, 6, new Piece(Color.RED, PieceType.PAWN, true));

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 4);
        // 向上到(4,5)为止，不能到(4,6)及以上
        boolean canReachBlocked = false;
        for (int[] m : moves) {
            if (m[0] == 4 && m[1] >= 6) canReachBlocked = true;
        }
        assertFalse(canReachBlocked, "车不能越过己方棋子");
    }

    @Test
    public void testRookCaptureEnemy() {
        // 车可以吃掉对方棋子
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 4, new Piece(Color.RED, PieceType.ROOK, true));
        testBoard.setPiece(4, 7, new Piece(Color.BLACK, PieceType.PAWN, true));

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 4);
        boolean canCapture = false;
        for (int[] m : moves) {
            if (m[0] == 4 && m[1] == 7) canCapture = true;
        }
        assertTrue(canCapture, "车可以吃掉对方棋子");
    }

    // ========== 马走法测试 ==========

    @Test
    public void testKnightMoves() {
        // 在空棋盘中央放置红马
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 5, new Piece(Color.RED, PieceType.KNIGHT, true));

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 5);
        // 马在中央应有8个合法走法（无蹩马腿）
        assertEquals(8, moves.size(), "马在中央应有8个合法走法");
    }

    @Test
    public void testKnightBlockedLeg() {
        // 马被蹩马腿
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 5, new Piece(Color.RED, PieceType.KNIGHT, true));
        testBoard.setPiece(4, 6, new Piece(Color.RED, PieceType.PAWN, true)); // 蹩上方马腿

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 5);
        // 向上跳的两个位置被蹩马腿
        boolean canJumpUp = false;
        for (int[] m : moves) {
            if (m[0] == 3 && m[1] == 7) canJumpUp = true;
            if (m[0] == 5 && m[1] == 7) canJumpUp = true;
        }
        assertFalse(canJumpUp, "蹩马腿后不能向上跳");
    }

    // ========== 炮走法测试 ==========

    @Test
    public void testCannonMovesWithoutScreen() {
        // 炮无炮架时只能走直线
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 4, new Piece(Color.RED, PieceType.CANNON, true));

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 4);
        // 验证所有走法都是移动到空位（无吃子）
        for (int[] m : moves) {
            assertNull(testBoard.getPiece(m[0], m[1]), "无炮架时炮只能走到空位");
        }
    }

    @Test
    public void testCannonCaptureWithScreen() {
        // 炮有炮架时可以吃子
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 4, new Piece(Color.RED, PieceType.CANNON, true));
        testBoard.setPiece(4, 6, new Piece(Color.RED, PieceType.PAWN, true)); // 炮架
        testBoard.setPiece(4, 8, new Piece(Color.BLACK, PieceType.ROOK, true)); // 目标

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 4);
        boolean canCapture = false;
        for (int[] m : moves) {
            if (m[0] == 4 && m[1] == 8) canCapture = true;
        }
        assertTrue(canCapture, "炮有炮架时可以吃掉对方棋子");

        // 炮不能越过目标
        boolean canGoBeyond = false;
        for (int[] m : moves) {
            if (m[0] == 4 && m[1] > 8) canGoBeyond = true;
        }
        assertFalse(canGoBeyond, "炮不能越过目标");
    }

    // ========== 兵走法测试 ==========

    @Test
    public void testPawnMovesBeforeCrossingRiver() {
        // 红兵在己方半场（y <= 4），只能前进
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 3, new Piece(Color.RED, PieceType.PAWN, true));

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 3);
        assertEquals(1, moves.size(), "过河前兵只能前进一格");
        assertEquals(4, moves.get(0)[0]);
        assertEquals(4, moves.get(0)[1]);
    }

    @Test
    public void testPawnMovesAfterCrossingRiver() {
        // 红兵过河后（y >= 5），可以前进和左右
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 5, new Piece(Color.RED, PieceType.PAWN, true));

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 5);
        assertTrue(moves.size() >= 2, "过河后兵至少可以前进和左右");
    }

    // ========== 士走法测试 ==========

    @Test
    public void testGuardMovesInPalace() {
        // 暗士只能在九宫内斜走
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 1, new Piece(Color.RED, PieceType.GUARD, false)); // 暗士

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 1);
        for (int[] m : moves) {
            assertTrue(m[0] >= 3 && m[0] <= 5, "暗士只能在九宫内");
            assertTrue(m[1] >= 0 && m[1] <= 2, "暗士只能在九宫内");
        }
    }

    @Test
    public void testGuardCanCrossRiverWhenVisible() {
        // 明士可以过河（从己方半场走到对方半场）
        Board testBoard = createEmptyBoard();
        // 在(4,2)位置放明士，斜走到(3,3)或(5,3)即过河
        testBoard.setPiece(4, 2, new Piece(Color.RED, PieceType.GUARD, true)); // 明士

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 4, 2);
        // 明士可以走到九宫外（y > 2 即过河）
        boolean canGoOutside = false;
        for (int[] m : moves) {
            if (m[1] > 2) canGoOutside = true;
        }
        assertTrue(canGoOutside, "明士可以过河");
    }

    // ========== 象走法测试 ==========

    @Test
    public void testBishopBlockedByEye() {
        // 象被塞象眼
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(2, 0, new Piece(Color.RED, PieceType.BISHOP, true));
        testBoard.setPiece(3, 1, new Piece(Color.RED, PieceType.PAWN, true)); // 塞象眼

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 2, 0);
        // 被塞象眼的方向不能走
        boolean canGoBlocked = false;
        for (int[] m : moves) {
            if (m[0] == 4 && m[1] == 2) canGoBlocked = true;
        }
        assertFalse(canGoBlocked, "塞象眼后不能走");
    }

    // ========== 将军/将死/困毙测试 ==========

    @Test
    public void testIsInCheck() {
        // 构造一个被将军的局面
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 0, new Piece(Color.RED, PieceType.KING, true));
        testBoard.setPiece(4, 9, new Piece(Color.BLACK, PieceType.KING, true));
        testBoard.setPiece(4, 5, new Piece(Color.BLACK, PieceType.ROOK, true)); // 黑车将军

        assertTrue(RuleValidator.isInCheck(testBoard, Color.RED), "红方应被将军");
        assertFalse(RuleValidator.isInCheck(testBoard, Color.BLACK), "黑方不应被将军");
    }

    @Test
    public void testIsCheckmate() {
        // 构造一个将死的局面：红帅在(4,0)，被黑车在(0,0)将军
        // 红帅所有可走位置都被黑车攻击
        // 注意：黑将在(3,9)不同列，避免"将帅对面"导致红帅能吃掉黑将
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 0, new Piece(Color.RED, PieceType.KING, true));
        testBoard.setPiece(3, 9, new Piece(Color.BLACK, PieceType.KING, true));
        // 黑车在(0,0)将军红帅(4,0) - 同列
        testBoard.setPiece(0, 0, new Piece(Color.BLACK, PieceType.ROOK, true));
        // 黑车在(8,1)控制(4,1) - 同列
        testBoard.setPiece(8, 1, new Piece(Color.BLACK, PieceType.ROOK, true));
        // 黑车在(0,1)控制(3,0) - 同列
        testBoard.setPiece(0, 1, new Piece(Color.BLACK, PieceType.ROOK, true));
        // 黑车在(8,0)控制(5,0) - 同列
        testBoard.setPiece(8, 0, new Piece(Color.BLACK, PieceType.ROOK, true));

        // 红帅在(4,0)被(0,0)黑车将军
        // 红帅可走位置：(3,0)被(0,1)黑车攻击，(5,0)被(8,0)黑车攻击，(4,1)被(8,1)黑车攻击
        // 红帅不能走到(4,9)因为黑将在(3,9)不同列
        assertTrue(RuleValidator.isCheckmate(testBoard, Color.RED), "红方应被将死");
    }

    @Test
    public void testIsStalemate() {
        // 构造一个困毙的局面（无合法走法但未被将军）
        // 注意：黑将在(3,9)不同列，避免"将帅对面"
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 0, new Piece(Color.RED, PieceType.KING, true));
        testBoard.setPiece(3, 9, new Piece(Color.BLACK, PieceType.KING, true));
        // 红帅在(4,0)，可走到(3,0)、(5,0)、(4,1)
        // 用黑车攻击红帅的逃逸位置
        // 黑车在(3,1)控制(3,0) - 同列
        testBoard.setPiece(3, 1, new Piece(Color.BLACK, PieceType.ROOK, true));
        // 黑车在(5,1)控制(5,0) - 同列
        testBoard.setPiece(5, 1, new Piece(Color.BLACK, PieceType.ROOK, true));
        // 黑车在(4,2)控制(4,1) - 同列
        testBoard.setPiece(4, 2, new Piece(Color.BLACK, PieceType.ROOK, true));
        // 用暗子红士阻挡红帅的逃逸路线（暗子士不可过河，不能移动）
        // 暗子士在(3,0)阻挡红帅走到(3,0)
        testBoard.setPiece(3, 0, new Piece(Color.RED, PieceType.GUARD, false));
        // 暗子士在(5,0)阻挡红帅走到(5,0)
        testBoard.setPiece(5, 0, new Piece(Color.RED, PieceType.GUARD, false));
        // 暗子士在(4,1)阻挡红帅走到(4,1)
        testBoard.setPiece(4, 1, new Piece(Color.RED, PieceType.GUARD, false));
        
        // 现在红帅在(4,0)不被将军
        // 红帅不能走到(3,0)因为被己方暗子士阻挡
        // 红帅不能走到(5,0)因为被己方暗子士阻挡
        // 红帅不能走到(4,1)因为被己方暗子士阻挡
        // 暗子士不能过河（在己方半场(0-4行)，但暗子士只能走斜一格，且(3,0)(5,0)(4,1)的士都在九宫外，不能移动）
        // 所以红方被困毙！
        assertTrue(RuleValidator.isStalemate(testBoard, Color.RED), "红方应被困毙");
    }

    // ========== 不应将测试 ==========

    @Test
    public void testMoveExposesCheck() {
        // 不应将规则：不强制应将，允许走子后己方仍被将军
        // 对方可通过吃掉将帅获胜
        Board testBoard = createEmptyBoard();
        testBoard.setPiece(4, 0, new Piece(Color.RED, PieceType.KING, true));
        testBoard.setPiece(4, 9, new Piece(Color.BLACK, PieceType.KING, true));
        testBoard.setPiece(0, 0, new Piece(Color.RED, PieceType.ROOK, true)); // 红车挡在将前
        testBoard.setPiece(0, 5, new Piece(Color.BLACK, PieceType.ROOK, true)); // 黑车

        // 红车离开后，黑车直接将军，但不应将规则允许此走法
        String result = RuleValidator.validateMove(testBoard, 0, 0, 0, 1, Color.RED);
        assertNull(result, "不应将规则：走子后己方被将军仍为合法走法");
    }

    // ========== 暗子走法测试 ==========

    @Test
    public void testHiddenPieceMovesByInitialType() {
        // 暗子按初始位置走法
        Board testBoard = createEmptyBoard();
        // 在(0,0)位置放一个暗子，初始类型为车
        testBoard.setPiece(0, 0, new Piece(Color.RED, null, false));

        List<int[]> moves = RuleValidator.getValidMoves(testBoard, 0, 0);
        // 暗子按车走法，应有直线走法
        assertTrue(moves.size() > 0, "暗子（初始为车）应有合法走法");
    }

    // ========== 辅助方法 ==========

    private Board createEmptyBoard() {
        Board b = new Board();
        // 清空棋盘
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                b.removePiece(col, row);
            }
        }
        return b;
    }
}
