package com.chessmod.server;

import com.chessmod.net.S2CStatePayload;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative lobby + room manager. All state is in-memory; stats persist via StatsManager.
 */
public final class RoomManager {
    private static final Map<Integer, GameRoom> ROOMS = new LinkedHashMap<>();
    private static int nextId = 1;

    private RoomManager() {
    }

    public static void reset() {
        ROOMS.clear();
        nextId = 1;
    }

    /** Entry point for a C2S action. Called on the server thread. */
    public static void handleAction(MinecraftServer server, ServerPlayerEntity player, String rawJson) {
        JsonObject json;
        try {
            json = JsonParser.parseString(rawJson).getAsJsonObject();
        } catch (Exception e) {
            return;
        }
        String action = json.has("action") ? json.get("action").getAsString() : "";
        switch (action) {
            case "lobby" -> sendLobby(server, player);
            case "challenge" -> handleChallenge(server, player, json);
            case "accept" -> handleAccept(server, player, json);
            case "open" -> handleOpen(server, player, json);
            case "join" -> handleJoin(server, player, json);
            case "leave" -> handleLeave(server, player, json);
            case "move" -> handleMove(server, player, json);
            case "chat" -> handleChat(server, player, json);
            case "resign" -> handleResign(server, player, json);
            case "cancel" -> handleCancel(server, player, json);
            default -> { }
        }
    }

    // ---- lookups / send helpers ----
    private static GameRoom room(JsonObject json) {
        return json.has("room") ? ROOMS.get(json.get("room").getAsInt()) : null;
    }

    private static ServerPlayerEntity byId(MinecraftServer server, UUID id) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (p.getUuid().equals(id)) return p;
        }
        return null;
    }

    private static void send(ServerPlayerEntity player, JsonObject json) {
        if (player == null) return;
        ServerPlayNetworking.send(player, new S2CStatePayload(json.toString()));
    }

    private static void toast(ServerPlayerEntity player, String text) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "toast");
        o.addProperty("text", text);
        send(player, o);
    }

    private static String roleOf(GameRoom room, UUID viewer) {
        if (viewer.equals(room.white)) return "white";
        if (viewer.equals(room.black)) return "black";
        if (room.spectators.contains(viewer)) return "spectator";
        return "none";
    }

    // ---- lobby ----
    public static void sendLobby(MinecraftServer server, ServerPlayerEntity viewer) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "lobby");

        PlayerProfile self = StatsManager.getOrCreate(viewer.getUuid(), viewer.getName().getString());
        o.add("self", profileJson(self, viewer.getName().getString()));

        JsonArray players = new JsonArray();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            PlayerProfile prof = StatsManager.getOrCreate(p.getUuid(), p.getName().getString());
            players.add(profileJson(prof, p.getName().getString()));
        }
        o.add("players", players);

        JsonArray rooms = new JsonArray();
        for (GameRoom room : ROOMS.values()) {
            if ("finished".equals(room.status)) continue;
            JsonObject r = new JsonObject();
            r.addProperty("id", room.id);
            r.addProperty("white", room.whiteName);
            r.addProperty("black", room.blackName);
            r.addProperty("status", room.status);
            r.addProperty("you", roleOf(room, viewer.getUuid()));
            rooms.add(r);
        }
        o.add("rooms", rooms);

        send(viewer, o);
    }

    private static JsonObject profileJson(PlayerProfile prof, String name) {
        JsonObject p = new JsonObject();
        p.addProperty("name", name);
        p.addProperty("wins", prof.wins);
        p.addProperty("games", prof.games);
        p.addProperty("rating", prof.rating);
        p.addProperty("winRate", prof.winRatePercent());
        return p;
    }

    public static void broadcastLobby(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            sendLobby(server, p);
        }
    }

    // ---- actions ----
    private static void handleChallenge(MinecraftServer server, ServerPlayerEntity player, JsonObject json) {
        String oppName = json.has("opponent") ? json.get("opponent").getAsString() : "";
        ServerPlayerEntity opp = null;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (p.getName().getString().equals(oppName)) { opp = p; break; }
        }
        if (opp == null) { toast(player, "Player not found: " + oppName); return; }
        if (opp.getUuid().equals(player.getUuid())) { toast(player, "You cannot challenge yourself."); return; }
        for (GameRoom r : ROOMS.values()) {
            boolean pair = (r.white.equals(player.getUuid()) && r.black.equals(opp.getUuid()))
                    || (r.white.equals(opp.getUuid()) && r.black.equals(player.getUuid()));
            if (pair && ("waiting".equals(r.status) || "active".equals(r.status))) {
                toast(player, "You already have a game with " + oppName + ".");
                return;
            }
        }
        GameRoom room = new GameRoom(nextId++, player.getUuid(), player.getName().getString(),
                opp.getUuid(), opp.getName().getString());
        ROOMS.put(room.id, room);
        toast(player, "Challenge sent to " + opp.getName().getString() + ".");
        toast(opp, player.getName().getString() + " challenged you! Open the Chess menu to accept.");
        broadcastLobby(server);
    }

    private static void handleAccept(MinecraftServer server, ServerPlayerEntity player, JsonObject json) {
        GameRoom room = room(json);
        if (room == null) return;
        if (!"waiting".equals(room.status)) { toast(player, "Game already started."); return; }
        if (!room.isParticipant(player.getUuid())) { toast(player, "This is not your game."); return; }
        room.start();
        broadcastGame(server, room);
        broadcastLobby(server);
    }

    private static void handleOpen(MinecraftServer server, ServerPlayerEntity player, JsonObject json) {
        GameRoom room = room(json);
        if (room == null || room.board == null) return;
        sendGameTo(player, room);
        for (String[] c : room.chat) sendChatTo(player, room.id, c[0], c[1]);
    }

    private static void handleJoin(MinecraftServer server, ServerPlayerEntity player, JsonObject json) {
        GameRoom room = room(json);
        if (room == null) return;
        if (!room.isParticipant(player.getUuid())) {
            room.spectators.add(player.getUuid());
        }
        sendGameTo(player, room);
        for (String[] c : room.chat) sendChatTo(player, room.id, c[0], c[1]);
    }

    private static void handleLeave(MinecraftServer server, ServerPlayerEntity player, JsonObject json) {
        GameRoom room = room(json);
        if (room == null) return;
        room.spectators.remove(player.getUuid());
    }

    private static void handleMove(MinecraftServer server, ServerPlayerEntity player, JsonObject json) {
        GameRoom room = room(json);
        if (room == null || room.board == null) return;
        if (!"active".equals(room.status)) return;
        UUID u = player.getUuid();
        boolean isWhite = u.equals(room.white);
        boolean isBlack = u.equals(room.black);
        if (!isWhite && !isBlack) { toast(player, "Spectators cannot move."); return; }
        if (room.board.whiteToMove() != isWhite) { toast(player, "It is not your turn."); return; }
        String from = json.has("from") ? json.get("from").getAsString() : null;
        String to = json.has("to") ? json.get("to").getAsString() : null;
        String promo = json.has("promo") ? json.get("promo").getAsString() : null;
        if (!room.board.tryMove(from, to, promo)) { toast(player, "Illegal move."); return; }
        broadcastGame(server, room);
        checkGameEnd(server, room);
    }

    private static void handleChat(MinecraftServer server, ServerPlayerEntity player, JsonObject json) {
        GameRoom room = room(json);
        if (room == null) return;
        if (!room.isParticipant(player.getUuid())) { toast(player, "Only the two players can chat."); return; }
        String text = json.has("text") ? json.get("text").getAsString().trim() : "";
        if (text.isEmpty()) return;
        if (text.length() > 200) text = text.substring(0, 200);
        String name = player.getName().getString();
        room.chat.add(new String[]{name, text});
        broadcastChat(server, room, name, text);
    }

    private static void handleResign(MinecraftServer server, ServerPlayerEntity player, JsonObject json) {
        GameRoom room = room(json);
        if (room == null || room.board == null) return;
        if (!"active".equals(room.status)) return;
        UUID u = player.getUuid();
        if (!room.isParticipant(u)) return;
        String res = u.equals(room.white) ? "black_win" : "white_win";
        finishGame(server, room, res, "resign");
    }

    private static void handleCancel(MinecraftServer server, ServerPlayerEntity player, JsonObject json) {
        GameRoom room = room(json);
        if (room == null) return;
        if (!"waiting".equals(room.status)) { toast(player, "Cannot cancel a started game."); return; }
        if (!player.getUuid().equals(room.white) && !player.getUuid().equals(room.black)) return;
        UUID otherId = player.getUuid().equals(room.white) ? room.black : room.white;
        ROOMS.remove(room.id);
        ServerPlayerEntity other = byId(server, otherId);
        toast(other, "The challenge was cancelled.");
        broadcastLobby(server);
    }

    private static void checkGameEnd(MinecraftServer server, GameRoom room) {
        String st = room.board.status();
        if (st.startsWith("checkmate") || st.equals("stalemate")) {
            String res = st.equals("checkmate_white") ? "white_win"
                    : st.equals("checkmate_black") ? "black_win" : "draw";
            finishGame(server, room, res, st.equals("stalemate") ? "stalemate" : "checkmate");
        }
    }

    private static void finishGame(MinecraftServer server, GameRoom room, String result, String reason) {
        room.status = "finished";
        room.result = result;
        String label = resultLabel(result);
        StatsManager.applyResult(room.white, room.whiteName, room.black, room.blackName, result);
        room.chat.add(new String[]{"system", "Game over - " + label + " (" + reason + ")"});
        broadcastChat(server, room, "system", "Game over - " + label + " (" + reason + ")");
        broadcastGame(server, room);
        broadcastLobby(server);
    }

    static String resultLabel(String res) {
        return switch (res) {
            case "white_win" -> "White wins";
            case "black_win" -> "Black wins";
            case "draw" -> "Draw";
            default -> "Ongoing";
        };
    }

    private static JsonObject gameJson(GameRoom room, UUID viewer) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "game");
        o.addProperty("room", room.id);
        o.addProperty("board", room.board != null ? room.board.toFen() : "");
        o.addProperty("turn", room.board != null ? (room.board.whiteToMove() ? "w" : "b") : "w");
        o.addProperty("status", room.status);
        o.addProperty("result", room.result);
        o.addProperty("white", room.whiteName);
        o.addProperty("black", room.blackName);
        o.addProperty("you", roleOf(room, viewer));
        return o;
    }

    private static void broadcastGame(MinecraftServer server, GameRoom room) {
        send(byId(server, room.white), gameJson(room, room.white));
        send(byId(server, room.black), gameJson(room, room.black));
        for (UUID s : room.spectators) send(byId(server, s), gameJson(room, s));
    }

    private static void sendGameTo(ServerPlayerEntity player, GameRoom room) {
        send(player, gameJson(room, player.getUuid()));
    }

    private static void sendChatTo(ServerPlayerEntity p, int roomId, String from, String text) {
        if (p == null) return;
        JsonObject o = new JsonObject();
        o.addProperty("type", "chat");
        o.addProperty("room", roomId);
        o.addProperty("from", from);
        o.addProperty("text", text);
        send(p, o);
    }

    private static void broadcastChat(MinecraftServer server, GameRoom room, String from, String text) {
        sendChatTo(byId(server, room.white), room.id, from, text);
        sendChatTo(byId(server, room.black), room.id, from, text);
        for (UUID s : room.spectators) sendChatTo(byId(server, s), room.id, from, text);
    }
}


