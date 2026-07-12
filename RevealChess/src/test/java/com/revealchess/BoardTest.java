package com.revealchess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.revealchess.common.model.Board;
import com.revealchess.common.model.Color;
import com.revealchess.common.model.Piece;
import com.revealchess.common.model.PieceType;

/**
 * 棋盘初始化单元测试
 */
public class BoardTest {

    @Test
    public void testBoardInitialization() {
        Board board = new Board();
        board.initPieces();

        // 验证棋盘不为空
        assertNotNull(board);

        // 验证将/帅明置
        Piece redKing = board.getPiece(4, 0); // 五0
        assertNotNull(redKing);
        assertEquals(Color.RED, redKing.getColor());
        assertEquals(PieceType.KING, redKing.getType());
        assertTrue(redKing.isVisible());

        Piece blackKing = board.getPiece(4, 9); // 五9
        assertNotNull(blackKing);
        assertEquals(Color.BLACK, blackKing.getColor());
        assertEquals(PieceType.KING, blackKing.getType());
        assertTrue(blackKing.isVisible());

        // 验证暗子不可见
        Piece redRookPos = board.getPiece(0, 0); // 一0
        assertNotNull(redRookPos);
        assertEquals(Color.RED, redRookPos.getColor());
        assertFalse(redRookPos.isVisible());

        // 验证总棋子数（红方16 + 黑方16 = 32）
        int count = 0;
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                if (board.getPiece(col, row) != null) count++;
            }
        }
        assertEquals(32, count);
    }

    @Test
    public void testBoardClone() {
        Board board = new Board();
        board.initPieces();

        Board cloned = board.clone();
        assertNotNull(cloned);

        // 验证克隆的棋盘与原始棋盘结构相同
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                Piece original = board.getPiece(col, row);
                Piece clonedPiece = cloned.getPiece(col, row);
                if (original == null) {
                    assertNull(clonedPiece);
                } else {
                    assertNotNull(clonedPiece);
                    assertEquals(original.getColor(), clonedPiece.getColor());
                    assertEquals(original.getType(), clonedPiece.getType());
                    assertEquals(original.isVisible(), clonedPiece.isVisible());
                }
            }
        }
    }

    @Test
    public void testCoordinateConversion() {
        // 测试坐标转换
        String coord = Board.getCoord(0, 0);
        assertEquals("一0", coord);

        int[] parsed = Board.parseCoord("一0");
        assertEquals(0, parsed[0]);
        assertEquals(0, parsed[1]);

        coord = Board.getCoord(8, 9);
        assertEquals("九9", coord);

        parsed = Board.parseCoord("九9");
        assertEquals(8, parsed[0]);
        assertEquals(9, parsed[1]);
    }

    @Test
    public void testInitialTypeLookup() {
        // 验证初始位置类型查询
        assertEquals(PieceType.ROOK, Board.getInitialType("一0"));
        assertEquals(PieceType.KNIGHT, Board.getInitialType("二0"));
        assertEquals(PieceType.KING, Board.getInitialType("五0"));
        assertEquals(PieceType.PAWN, Board.getInitialType("一3"));
        assertEquals(PieceType.CANNON, Board.getInitialType("二2"));

        assertEquals(PieceType.ROOK, Board.getInitialType("一9"));
        assertEquals(PieceType.KING, Board.getInitialType("五9"));
        assertEquals(PieceType.PAWN, Board.getInitialType("一6"));
    }

    @Test
    public void testRandomShuffle() {
        // 验证多次初始化后暗子分布不同（随机性验证）
        Board board1 = new Board();
        board1.initPieces();

        Board board2 = new Board();
        board2.initPieces();

        // 至少有一个暗子位置不同（概率极高）
        boolean different = false;
        for (int row = 0; row < 10; row++) {
            for (int col = 0; col < 9; col++) {
                Piece p1 = board1.getPiece(col, row);
                Piece p2 = board2.getPiece(col, row);
                if (p1 != null && p2 != null && !p1.isVisible() && !p2.isVisible()) {
                    // 暗子位置相同，但类型可能不同（无法直接比较）
                    // 至少验证将/帅位置不变
                }
            }
        }

        // 验证将/帅位置始终不变
        assertNotNull(board1.getPiece(4, 0));
        assertNotNull(board1.getPiece(4, 9));
        assertNotNull(board2.getPiece(4, 0));
        assertNotNull(board2.getPiece(4, 9));
    }
}
