package com.chessmod.game;

import java.util.ArrayList;
import java.util.List;

/**
 * Self-contained chess engine.
 * Square indexing: index = rank * 8 + file, where file 0 = 'a', rank 0 = rank '1'.
 * So 0 = a1 ... 7 = h1 ... 56 = a8 ... 63 = h8.
 * Pieces: white = uppercase (PNBRQK), black = lowercase (pnbrqk), empty = 0.
 */
public class ChessBoard {
    public static class Move {
        public final int from;
        public final int to;
        public final char promo; // 0 if not a promotion
        public final boolean castle;

        Move(int from, int to, char promo, boolean castle) {
            this.from = from;
            this.to = to;
            this.promo = promo;
            this.castle = castle;
        }
    }

    private char[] squares = new char[64];
    private boolean whiteToMove = true;
    private boolean wK, wQ, bK, bQ; // castling rights
    private int ep = -1;            // en-passant target square index, -1 none

    public ChessBoard() {
        loadFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1");
    }

    public static ChessBoard fromFen(String fen) {
        ChessBoard b = new ChessBoard();
        b.loadFen(fen);
        return b;
    }

    // ---- helpers ----
    static int index(int file, int rank) { return rank * 8 + file; }
    static int fileOf(int sq) { return sq & 7; }
    static int rankOf(int sq) { return sq >> 3; }
    static boolean isWhite(char c) { return c >= 'A' && c <= 'Z'; }
    static boolean isBlack(char c) { return c >= 'a' && c <= 'z'; }
    static boolean inBounds(int f, int r) { return f >= 0 && f < 8 && r >= 0 && r < 8; }

    public static int sq(String alg) {
        if (alg == null || alg.length() < 2) return -1;
        char f = alg.charAt(0), r = alg.charAt(1);
        if (f < 'a' || f > 'h' || r < '1' || r > '8') return -1;
        return index(f - 'a', r - '1');
    }

    public static String name(int sq) {
        if (sq < 0 || sq > 63) return "-";
        return "" + (char) ('a' + fileOf(sq)) + (char) ('1' + rankOf(sq));
    }

    public boolean whiteToMove() { return whiteToMove; }

    public char pieceAt(int file, int rank) { return squares[index(file, rank)]; }

    public String toFen() {
        StringBuilder sb = new StringBuilder();
        for (int r = 7; r >= 0; r--) {
            int empty = 0;
            for (int f = 0; f < 8; f++) {
                char p = squares[index(f, r)];
                if (p == 0) {
                    empty++;
                } else {
                    if (empty > 0) { sb.append(empty); empty = 0; }
                    sb.append(p);
                }
            }
            if (empty > 0) sb.append(empty);
            if (r > 0) sb.append('/');
        }
        sb.append(whiteToMove ? " w " : " b ");
        String cast = "";
        if (wK) cast += "K";
        if (wQ) cast += "Q";
        if (bK) cast += "k";
        if (bQ) cast += "q";
        sb.append(cast.isEmpty() ? "-" : cast);
        sb.append(' ');
        sb.append(ep >= 0 ? name(ep) : "-");
        sb.append(" 0 1");
        return sb.toString();
    }

    public void loadFen(String fen) {
        squares = new char[64];
        wK = wQ = bK = bQ = false;
        ep = -1;
        whiteToMove = true;
        String[] parts = fen.trim().split("\\s+");
        String board = parts[0];
        int r = 7, f = 0;
        for (int i = 0; i < board.length(); i++) {
            char c = board.charAt(i);
            if (c == '/') { r--; f = 0; }
            else if (c >= '1' && c <= '8') { f += (c - '0'); }
            else { if (inBounds(f, r)) squares[index(f, r)] = c; f++; }
        }
        if (parts.length > 1) whiteToMove = parts[1].equals("w");
        if (parts.length > 2 && !parts[2].equals("-")) {
            String c = parts[2];
            wK = c.contains("K"); wQ = c.contains("Q");
            bK = c.contains("k"); bQ = c.contains("q");
        }
        if (parts.length > 3 && !parts[3].equals("-")) ep = sq(parts[3]);
    }

    // ---- move generation ----
    public List<Move> legalMoves() {
        List<Move> pseudo = new ArrayList<>();
        for (int sq = 0; sq < 64; sq++) {
            char p = squares[sq];
            if (p == 0) continue;
            if (isWhite(p) != whiteToMove) continue;
            genPiece(sq, p, pseudo);
        }
        List<Move> legal = new ArrayList<>();
        for (Move m : pseudo) {
            if (isLegal(m)) legal.add(m);
        }
        return legal;
    }

    private void genPiece(int sq, char p, List<Move> out) {
        boolean white = isWhite(p);
        switch (Character.toUpperCase(p)) {
            case 'P':
                genPawn(sq, white, out);
                break;
            case 'N':
                int[][] kn = {{1,2},{2,1},{2,-1},{1,-2},{-1,-2},{-2,-1},{-2,1},{-1,2}};
                addLeaps(sq, white, kn, out);
                break;
            case 'K':
                int[][] kg = {{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1},{0,-1},{1,-1}};
                addLeaps(sq, white, kg, out);
                genCastling(sq, white, out);
                break;
            case 'B':
                addSlides(sq, white, new int[][]{{1,1},{1,-1},{-1,1},{-1,-1}}, out);
                break;
            case 'R':
                addSlides(sq, white, new int[][]{{1,0},{-1,0},{0,1},{0,-1}}, out);
                break;
            case 'Q':
                addSlides(sq, white, new int[][]{{1,1},{1,-1},{-1,1},{-1,-1},{1,0},{-1,0},{0,1},{0,-1}}, out);
                break;
            default:
                break;
        }
    }

    private void addLeaps(int sq, boolean white, int[][] offs, List<Move> out) {
        int f = fileOf(sq), r = rankOf(sq);
        for (int[] o : offs) {
            int nf = f + o[0], nr = r + o[1];
            if (!inBounds(nf, nr)) continue;
            char t = squares[index(nf, nr)];
            if (t == 0 || isWhite(t) != white) out.add(new Move(sq, index(nf, nr), (char) 0, false));
        }
    }

    private void addSlides(int sq, boolean white, int[][] dirs, List<Move> out) {
        int f = fileOf(sq), r = rankOf(sq);
        for (int[] d : dirs) {
            int nf = f + d[0], nr = r + d[1];
            while (inBounds(nf, nr)) {
                char t = squares[index(nf, nr)];
                if (t == 0) {
                    out.add(new Move(sq, index(nf, nr), (char) 0, false));
                } else {
                    if (isWhite(t) != white) out.add(new Move(sq, index(nf, nr), (char) 0, false));
                    break;
                }
                nf += d[0]; nr += d[1];
            }
        }
    }

    private void genCastling(int sq, boolean white, List<Move> out) {
        if (white && sq == 4) {
            if (wK && squares[5] == 0 && squares[6] == 0 && squares[7] == 'R'
                    && !isSquareAttacked(4, true) && !isSquareAttacked(5, true)) {
                out.add(new Move(4, 6, (char) 0, true));
            }
            if (wQ && squares[3] == 0 && squares[2] == 0 && squares[1] == 0 && squares[0] == 'R'
                    && !isSquareAttacked(4, true) && !isSquareAttacked(3, true)) {
                out.add(new Move(4, 2, (char) 0, true));
            }
        } else if (!white && sq == 60) {
            if (bK && squares[61] == 0 && squares[62] == 0 && squares[63] == 'r'
                    && !isSquareAttacked(60, true) && !isSquareAttacked(61, true)) {
                out.add(new Move(60, 62, (char) 0, true));
            }
            if (bQ && squares[59] == 0 && squares[58] == 0 && squares[57] == 0 && squares[56] == 'r'
                    && !isSquareAttacked(60, true) && !isSquareAttacked(59, true)) {
                out.add(new Move(60, 58, (char) 0, true));
            }
        }
    }

    private void genPawn(int sq, boolean white, List<Move> out) {
        int f = fileOf(sq), r = rankOf(sq);
        int dir = white ? 1 : -1;
        int startRank = white ? 1 : 6;
        int promoRank = white ? 7 : 0;

        int nr = r + dir;
        if (inBounds(f, nr) && squares[index(f, nr)] == 0) {
            addPawnMove(sq, index(f, nr), nr, promoRank, out);
            if (r == startRank) {
                int nr2 = r + 2 * dir;
                if (inBounds(f, nr2) && squares[index(f, nr2)] == 0) {
                    out.add(new Move(sq, index(f, nr2), (char) 0, false));
                }
            }
        }
        for (int df = -1; df <= 1; df += 2) {
            int nf = f + df;
            if (!inBounds(nf, nr)) continue;
            int t = index(nf, nr);
            char tp = squares[t];
            if (tp != 0 && isWhite(tp) != white) {
                addPawnMove(sq, t, nr, promoRank, out);
            } else if (tp == 0 && t == ep) {
                out.add(new Move(sq, t, (char) 0, false));
            }
        }
    }

    private void addPawnMove(int from, int to, int toRank, int promoRank, List<Move> out) {
        if (toRank == promoRank) {
            out.add(new Move(from, to, 'Q', false));
            out.add(new Move(from, to, 'R', false));
            out.add(new Move(from, to, 'B', false));
            out.add(new Move(from, to, 'N', false));
        } else {
            out.add(new Move(from, to, (char) 0, false));
        }
    }

    // ---- legality & applying ----
    private boolean isLegal(Move m) {
        char[] saved = squares.clone();
        boolean sw = whiteToMove, cWK = wK, cWQ = wQ, cBK = bK, cBQ = bQ;
        int se = ep;
        boolean moverWhite = whiteToMove;
        applyUnchecked(m);
        boolean ok = !isSquareAttacked(kingSquare(moverWhite), moverWhite);
        squares = saved;
        whiteToMove = sw; wK = cWK; wQ = cWQ; bK = cBK; bQ = cBQ; ep = se;
        return ok;
    }

    public boolean tryMove(String fromAlg, String toAlg, String promo) {
        int from = sq(fromAlg), to = sq(toAlg);
        if (from < 0 || to < 0) return false;
        char want = (promo != null && !promo.isEmpty()) ? Character.toUpperCase(promo.charAt(0)) : 0;
        for (Move m : legalMoves()) {
            if (m.from == from && m.to == to) {
                if (m.promo != 0) {
                    char use = (want == 'Q' || want == 'R' || want == 'B' || want == 'N') ? want : 'Q';
                    applyUnchecked(new Move(m.from, m.to, use, false));
                } else {
                    applyUnchecked(m);
                }
                return true;
            }
        }
        return false;
    }

    private void applyUnchecked(Move m) {
        char p = squares[m.from];
        boolean moverWhite = isWhite(p);
        char captured = squares[m.to];
        int fFrom = fileOf(m.from), rFrom = rankOf(m.from);
        int fTo = fileOf(m.to), rTo = rankOf(m.to);

        // en-passant capture removes the pawn behind the target square
        if (Character.toUpperCase(p) == 'P' && squares[m.to] == 0 && fFrom != fTo) {
            int capSq = m.to + (moverWhite ? -8 : 8);
            if (capSq >= 0 && capSq < 64 && (squares[capSq] == 'p' || squares[capSq] == 'P')) {
                squares[capSq] = 0;
            }
        }

        squares[m.to] = p;
        squares[m.from] = 0;

        if (m.promo != 0 && Character.toUpperCase(p) == 'P') {
            squares[m.to] = moverWhite ? Character.toUpperCase(m.promo) : Character.toLowerCase(m.promo);
        }

        if (Character.toUpperCase(p) == 'K' && Math.abs(fTo - fFrom) == 2) {
            int rank = rFrom;
            if (fTo == 6) { // king side: rook h -> f
                squares[index(5, rank)] = squares[index(7, rank)];
                squares[index(7, rank)] = 0;
            } else if (fTo == 2) { // queen side: rook a -> d
                squares[index(3, rank)] = squares[index(0, rank)];
                squares[index(0, rank)] = 0;
            }
        }

        updateCastlingRights(m.from, m.to);

        ep = -1;
        if (Character.toUpperCase(p) == 'P' && Math.abs(rTo - rFrom) == 2) {
            ep = (m.from + m.to) / 2;
        }

        whiteToMove = !whiteToMove;
    }

    private void updateCastlingRights(int from, int to) {
        if (from == 4 || to == 4) { wK = false; wQ = false; }
        if (from == 0 || to == 0) wQ = false;
        if (from == 7 || to == 7) wK = false;
        if (from == 60 || to == 60) { bK = false; bQ = false; }
        if (from == 56 || to == 56) bQ = false;
        if (from == 63 || to == 63) bK = false;
    }

    private int kingSquare(boolean white) {
        char k = white ? 'K' : 'k';
        for (int i = 0; i < 64; i++) if (squares[i] == k) return i;
        return -1;
    }

    public boolean isSquareAttacked(int target, boolean byWhite) {
        if (target < 0) return false;
        for (int s = 0; s < 64; s++) {
            char p = squares[s];
            if (p == 0 || isWhite(p) != byWhite) continue;
            if (pieceAttacks(s, target, p)) return true;
        }
        return false;
    }

    private boolean pieceAttacks(int from, int to, char p) {
        int df = fileOf(to) - fileOf(from);
        int dr = rankOf(to) - rankOf(from);
        switch (Character.toUpperCase(p)) {
            case 'P':
                return Math.abs(df) == 1 && (isWhite(p) ? dr == 1 : dr == -1);
            case 'N':
                return (Math.abs(df) == 1 && Math.abs(dr) == 2) || (Math.abs(df) == 2 && Math.abs(dr) == 1);
            case 'K':
                return Math.max(Math.abs(df), Math.abs(dr)) == 1;
            case 'B':
                return Math.abs(df) == Math.abs(dr) && df != 0 && pathClear(from, to);
            case 'R':
                return (df == 0 || dr == 0) && (df != 0 || dr != 0) && pathClear(from, to);
            case 'Q':
                boolean straight = (df == 0 || dr == 0) && (df != 0 || dr != 0);
                boolean diag = Math.abs(df) == Math.abs(dr) && df != 0;
                return (straight || diag) && pathClear(from, to);
            default:
                return false;
        }
    }

    private boolean pathClear(int from, int to) {
        int df = Integer.signum(fileOf(to) - fileOf(from));
        int dr = Integer.signum(rankOf(to) - rankOf(from));
        int f = fileOf(from) + df, r = rankOf(from) + dr;
        while (f != fileOf(to) || r != rankOf(to)) {
            if (squares[index(f, r)] != 0) return false;
            f += df; r += dr;
        }
        return true;
    }

    // ---- game status ----
    /**
     * Returns one of: "ongoing", "check", "checkmate_white", "checkmate_black", "stalemate".
     * "checkmate_white" means White delivered checkmate (White wins).
     */
    public String status() {
        boolean side = whiteToMove;
        boolean inCheck = isSquareAttacked(kingSquare(side), side);
        boolean hasMove = !legalMoves().isEmpty();
        if (!hasMove) {
            if (inCheck) {
                // side to move is mated -> the other side wins
                return side ? "checkmate_black" : "checkmate_white";
            }
            return "stalemate";
        }
        return inCheck ? "check" : "ongoing";
    }

    public boolean isGameOver() {
        String s = status();
        return s.startsWith("checkmate") || s.equals("stalemate");
    }
}

