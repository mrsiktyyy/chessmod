package com.chessmod;

import com.chessmod.net.C2SActionPayload;
import com.chessmod.net.ChessNetworking;
import com.chessmod.server.RoomManager;
import com.chessmod.server.StatsManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ChessMod implements ModInitializer {
    public static final String MOD_ID = "chessmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ChessNetworking.registerPayloads();

        ServerPlayNetworking.registerGlobalReceiver(C2SActionPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            MinecraftServer server = context.server();
            if (server == null) return;
            String json = payload.json();
            // handlers run off-thread; hop onto the server thread
            server.execute(() -> RoomManager.handleAction(server, player, json));
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            StatsManager.load();
            RoomManager.reset();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            StatsManager.save();
            RoomManager.reset();
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.player;
            server.execute(() -> RoomManager.sendLobby(server, player));
        });

        LOGGER.info("Chess Mod initialized.");
    }
}
