package com.quadcore.Ratingup.service;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TacticalPatternDetectorTest {

    @Test
    void detectsKnightForkAgainstKingAndRook() {
        Board board = new Board();
        board.loadFromFen("r3k2r/8/8/3N4/8/8/8/4K3 w - - 0 1");
        Move forkMove = new Move(Square.D5, Square.C7);
        board.doMove(forkMove);

        assertTrue(TacticalPatternDetector.isFork(board, forkMove));
    }

    @Test
    void detectsPawnForkAgainstTwoMinorPieces() {
        Board board = new Board();
        board.loadFromFen("8/8/8/2n1b3/8/3P4/8/4K2k w - - 0 1");
        Move pawnFork = new Move(Square.D3, Square.D4);
        board.doMove(pawnFork);

        assertTrue(TacticalPatternDetector.isFork(board, pawnFork));
    }

    @Test
    void returnsFalseForNormalOpeningMoveAndNullInputs() {
        Board board = new Board();
        Move e2e4 = new Move(Square.E2, Square.E4);
        board.doMove(e2e4);

        assertFalse(TacticalPatternDetector.isFork(board, e2e4));
        assertFalse(TacticalPatternDetector.isFork(null, e2e4));
        assertFalse(TacticalPatternDetector.isFork(board, null));
    }
}
