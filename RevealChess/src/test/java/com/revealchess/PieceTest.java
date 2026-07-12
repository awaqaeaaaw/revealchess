package com.revealchess;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.revealchess.common.model.Color;
import com.revealchess.common.model.Piece;
import com.revealchess.common.model.PieceType;

/**
 * 棋子类单元测试
 */
public class PieceTest {

    @Test
    public void testPieceCreation() {
        Piece piece = new Piece(Color.RED, PieceType.ROOK, true);
        assertEquals(Color.RED, piece.getColor());
        assertEquals(PieceType.ROOK, piece.getType());
        assertTrue(piece.isVisible());
    }

    @Test
    public void testFlip() {
        Piece piece = new Piece(Color.RED, null, false);
        assertFalse(piece.isVisible());
        assertNull(piece.getType());

        piece.flip(PieceType.ROOK);
        assertTrue(piece.isVisible());
        assertEquals(PieceType.ROOK, piece.getType());
    }

    @Test
    public void testPieceClone() {
        Piece original = new Piece(Color.BLACK, PieceType.KNIGHT, true);
        Piece cloned = original.clone();

        assertEquals(original.getColor(), cloned.getColor());
        assertEquals(original.getType(), cloned.getType());
        assertEquals(original.isVisible(), cloned.isVisible());

        // 验证深拷贝：修改克隆不影响原对象
        cloned.setType(PieceType.ROOK);
        assertEquals(PieceType.KNIGHT, original.getType());
    }

    @Test
    public void testDisplayName() {
        Piece redRook = new Piece(Color.RED, PieceType.ROOK, true);
        assertEquals("红车", redRook.getDisplayName());

        Piece blackKing = new Piece(Color.BLACK, PieceType.KING, true);
        assertEquals("黑将/帅", blackKing.getDisplayName());

        Piece hiddenPiece = new Piece(Color.RED, null, false);
        assertTrue(hiddenPiece.getDisplayName().contains("?"));
    }
}
