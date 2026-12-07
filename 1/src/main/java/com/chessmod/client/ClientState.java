package com.chessmod.client;

import com.chessmod.net.C2SActionPayload;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** Client-side cache of the latest state pushed from the server. */
public final class ClientState {
    public static JsonObject lobby = new JsonObject();
    public static int lobbyVersion = 0;

    public static boolean hasGame = false;
    public static JsonObject game = new JsonObject();
    public static int gameVersion = 0;

    public static final List<String[]> chat = new ArrayList<>();
    public static String toast = null;
    public static long toastTime = 0L;

    public static String myName = "";

    private ClientState() {
    }

    public static void onLobby(JsonObject o) {
        lobby = o;
        lobbyVersion++;
        if (lobby.has("self")) {
            JsonObject self = lobby.getAsJsonObject("self");
            if (self.has("name")) myName = self.get("name").getAsString();
        }
    }

    public static void onGame(JsonObject o) {
        int room = o.has("room") ? o.get("room").getAsInt() : -1;
        int cur = currentRoom();
        if (!hasGame || cur != room) {
            chat.clear();
        }
        game = o;
        hasGame = true;
        gameVersion++;
    }

    public static void onChat(JsonObject o) {
        int room = o.has("room") ? o.get("room").getAsInt() : -1;
        if (room != currentRoom()) return;
        String from = o.has("from") ? o.get("from").getAsString() : "";
        String text = o.has("text") ? o.get("text").getAsString() : "";
        chat.add(new String[]{from, text});
        if (chat.size() > 100) chat.remove(0);
    }

    public static void toast(String text) {
        toast = text;
        toastTime = System.currentTimeMillis();
    }

    public static int currentRoom() {
        return (hasGame && game.has("room")) ? game.get("room").getAsInt() : -1;
    }

    public static String currentRole() {
        return game.has("you") ? game.get("you").getAsString() : "none";
    }

    public static void sendAction(JsonObject o) {
        if (net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(C2SActionPayload.ID)) {
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new C2SActionPayload(o.toString()));
        } else {
            toast("This server does not have Chess Mod installed.");
        }
    }

    public static void requestLobby() {
        JsonObject o = new JsonObject();
        o.addProperty("action", "lobby");
        sendAction(o);
    }

    public static void leaveGame(int room) {
        JsonObject o = new JsonObject();
        o.addProperty("action", "leave");
        o.addProperty("room", room);
        sendAction(o);
        hasGame = false;
        game = new JsonObject();
        chat.clear();
    }
}
