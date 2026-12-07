package com.chessmod.server;

import com.chessmod.game.ChessBoard;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A single chess room/game living in server memory. */
public class GameRoom {
    public final int id;
    public final UUID white;
    public final UUID black;
    public final String whiteName;
    public final String blackName;

    public String status = "waiting"; // waiting | active | finished
    public String result = "ongoing"; // ongoing | white_win | black_win | draw
    public ChessBoard board;

    public final List<String[]> chat = new ArrayList<>(); // entries: [name, text]
    public final Set<UUID> spectators = new HashSet<>();

    public GameRoom(int id, UUID white, String whiteName, UUID black, String blackName) {
        this.id = id;
        this.white = white;
        this.whiteName = whiteName;
        this.black = black;
        this.blackName = blackName;
    }

    public void start() {
        this.board = new ChessBoard();
        this.status = "active";
    }

    public boolean isParticipant(UUID u) {
        return u.equals(white) || u.equals(black);
    }

    public boolean isEmpty() {
        return false; // kept simple; rooms are removed explicitly
    }
}
