package com.quadcore.Ratingup.service;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;

import java.util.ArrayList;
import java.util.List;

public final class TacticalPatternDetector {

    private static final int[][] KNIGHT_DELTAS = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
    };

    private static final int[][] BISHOP_DIRS = {
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1}
    };

    private static final int[][] ROOK_DIRS = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1}
    };

    private static final int[][] KING_DELTAS = {
            {-1, -1}, {-1, 0}, {-1, 1},
            {0, -1}, {0, 1},
            {1, -1}, {1, 0}, {1, 1}
    };

    private TacticalPatternDetector() {
    }

    /**
     * Identifica se o lance executado gerou um ataque duplo (garfo) sobre duas ou mais peças
     * adversárias de valor relevante (não-peões) no tabuleiro após o movimento.
     */
    public static boolean isFork(Board boardAfterMove, Move move) {
        if (boardAfterMove == null || move == null || move.getTo() == null || move.getTo() == Square.NONE) {
            return false;
        }

        Square destination = move.getTo();
        Piece movedPiece = boardAfterMove.getPiece(destination);
        if (movedPiece == null || movedPiece == Piece.NONE) {
            return false;
        }

        Side attackerSide = movedPiece.getPieceSide();
        List<Square> attackedSquares = collectAttackedSquares(boardAfterMove, destination, movedPiece);

        int valuableTargets = 0;
        for (Square square : attackedSquares) {
            Piece target = boardAfterMove.getPiece(square);
            if (target != null
                    && target != Piece.NONE
                    && target.getPieceSide() != attackerSide
                    && target.getPieceType() != PieceType.PAWN) {
                valuableTargets++;
                if (valuableTargets >= 2) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<Square> collectAttackedSquares(Board board, Square origin, Piece piece) {
        String coord = origin.value();
        int file = coord.charAt(0) - 'A';
        int rank = coord.charAt(1) - '1';
        PieceType type = piece.getPieceType();

        return switch (type) {
            case PAWN -> collectPawnAttacks(file, rank, piece.getPieceSide());
            case KNIGHT -> collectStepAttacks(file, rank, KNIGHT_DELTAS);
            case BISHOP -> collectRayAttacks(board, file, rank, BISHOP_DIRS);
            case ROOK -> collectRayAttacks(board, file, rank, ROOK_DIRS);
            case QUEEN -> {
                List<Square> squares = new ArrayList<>(collectRayAttacks(board, file, rank, BISHOP_DIRS));
                squares.addAll(collectRayAttacks(board, file, rank, ROOK_DIRS));
                yield squares;
            }
            case KING -> collectStepAttacks(file, rank, KING_DELTAS);
            default -> List.of();
        };
    }

    private static List<Square> collectPawnAttacks(int file, int rank, Side side) {
        int dir = side == Side.WHITE ? 1 : -1;
        return collectStepAttacks(file, rank, new int[][]{{-1, dir}, {1, dir}});
    }

    private static List<Square> collectStepAttacks(int file, int rank, int[][] deltas) {
        List<Square> squares = new ArrayList<>();
        for (int[] delta : deltas) {
            int f = file + delta[0];
            int r = rank + delta[1];
            if (isInsideBoard(f, r)) {
                squares.add(squareAt(f, r));
            }
        }
        return squares;
    }

    private static List<Square> collectRayAttacks(Board board, int file, int rank, int[][] dirs) {
        List<Square> squares = new ArrayList<>();
        for (int[] dir : dirs) {
            int f = file + dir[0];
            int r = rank + dir[1];
            while (isInsideBoard(f, r)) {
                Square sq = squareAt(f, r);
                squares.add(sq);
                if (board.getPiece(sq) != Piece.NONE) {
                    break;
                }
                f += dir[0];
                r += dir[1];
            }
        }
        return squares;
    }

    private static boolean isInsideBoard(int file, int rank) {
        return file >= 0 && file < 8 && rank >= 0 && rank < 8;
    }

    private static Square squareAt(int file, int rank) {
        String name = "" + (char) ('A' + file) + (rank + 1);
        return Square.fromValue(name);
    }
}
