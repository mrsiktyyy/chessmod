
package com.chessmod.client;

import com.chessmod.net.S2CStatePayload;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;

import org.lwjgl.glfw.GLFW;

public class ChessModClient implements ClientModInitializer {
    private static KeyBinding openKey;

    private static final KeyBinding.Category CHESSMOD_CATEGORY =
            KeyBinding.Category.create(Identifier.of("chessmod", "main"));

    @Override
    public void onInitializeClient() {

        // Клавиша открытия шахматного меню — K
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.chessmod.open",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                CHESSMOD_CATEGORY
        ));

        ClientPlayNetworking.registerGlobalReceiver(S2CStatePayload.ID, (payload, context) -> {
            JsonObject o;
            try {
                o = JsonParser.parseString(payload.json()).getAsJsonObject();
            } catch (Exception e) {
                return;
            }
            context.client().execute(() -> handle(o));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    client.setScreen(new ChessMainScreen());
                }
            }
        });
    }

    private static void handle(JsonObject o) {
        String type = o.has("type") ? o.get("type").getAsString() : "";
        switch (type) {
            case "lobby" -> ClientState.onLobby(o);
            case "game" -> {
                ClientState.onGame(o);
                String you = ClientState.currentRole();
                String status = o.has("status") ? o.get("status").getAsString() : "";
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.currentScreen == null && "active".equals(status)
                        && ("white".equals(you) || "black".equals(you))) {
                    client.setScreen(new ChessGameScreen());
                }
            }
            case "chat" -> ClientState.onChat(o);
            case "toast" -> ClientState.toast(o.has("text") ? o.get("text").getAsString() : "");
            default -> { }
        }
    }
}
