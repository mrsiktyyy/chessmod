package com.chessmod.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Client -> Server action. The whole action is encoded as a single JSON string
 * to keep the network surface tiny and version-resilient.
 */
public record C2SActionPayload(String json) implements CustomPayload {
    public static final CustomPayload.Id<C2SActionPayload> ID =
            new CustomPayload.Id<>(Identifier.of("chessmod", "c2s_action"));

    public static final PacketCodec<RegistryByteBuf, C2SActionPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, C2SActionPayload::json, C2SActionPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
