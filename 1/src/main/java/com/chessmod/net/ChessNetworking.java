package com.chessmod.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/**
 * Registers the two custom payload types on both sides.
 * Must be called from the common initializer.
 */
public final class ChessNetworking {
    private ChessNetworking() {
    }

    public static void registerPayloads() {
        PayloadTypeRegistry.playC2S().register(C2SActionPayload.ID, C2SActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(S2CStatePayload.ID, S2CStatePayload.CODEC);
    }
}
