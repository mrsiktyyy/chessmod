import com.chessmod.game.ChessBoard;

/** Standalone smoke tests; run with the commands in BUILDING.md. */
public final class ChessBoardSmokeTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static long perft(ChessBoard board, int depth) {
        if (depth == 0) return 1;
        long nodes = 0;
        for (ChessBoard.Move move : board.legalMoves()) {
            ChessBoard child = ChessBoard.fromFen(board.toFen());
            String promotion = move.promo == 0 ? null : String.valueOf(move.promo);
            check(child.tryMove(ChessBoard.name(move.from), ChessBoard.name(move.to), promotion),
                    "Generated move rejected: " + ChessBoard.name(move.from) + ChessBoard.name(move.to));
            nodes += perft(child, depth - 1);
        }
        return nodes;
    }

    public static void main(String[] args) {
        ChessBoard start = new ChessBoard();
        long[] expected = {20, 400, 8902, 197281};
        for (int depth = 1; depth <= expected.length; depth++) {
            check(perft(start, depth) == expected[depth - 1], "Initial-position perft failed at depth " + depth);
        }

        ChessBoard castle = ChessBoard.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        check(castle.tryMove("e1", "g1", null), "White kingside castling failed");
        check(castle.pieceAt(5, 0) == 'R' && castle.pieceAt(6, 0) == 'K', "Castling rook/king placement failed");

        ChessBoard ep = new ChessBoard();
        check(ep.tryMove("e2", "e4", null), "e2-e4 failed");
        check(ep.tryMove("a7", "a6", null), "a7-a6 failed");
        check(ep.tryMove("e4", "e5", null), "e4-e5 failed");
        check(ep.tryMove("d7", "d5", null), "d7-d5 failed");
        check(ep.tryMove("e5", "d6", null), "En-passant capture failed");
        check(ep.pieceAt(3, 4) == 0 && ep.pieceAt(3, 5) == 'P', "En-passant board state failed");

        ChessBoard promotion = ChessBoard.fromFen("4k3/P7/8/8/8/8/8/4K3 w - - 0 1");
        check(promotion.tryMove("a7", "a8", "N"), "Knight promotion failed");
        check(promotion.pieceAt(0, 7) == 'N', "Promotion piece incorrect");

        ChessBoard mate = new ChessBoard();
        check(mate.tryMove("f2", "f3", null), "Fool's mate 1 failed");
        check(mate.tryMove("e7", "e5", null), "Fool's mate 2 failed");
        check(mate.tryMove("g2", "g4", null), "Fool's mate 3 failed");
        check(mate.tryMove("d8", "h4", null), "Fool's mate 4 failed");
        check("checkmate_black".equals(mate.status()), "Checkmate detection failed");

        System.out.println("ChessBoard smoke tests passed.");
    }
}
