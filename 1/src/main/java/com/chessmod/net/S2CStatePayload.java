package com.chessmod.net;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Server -> Client state. Encoded as a single JSON string; the "type" field
 * inside the JSON decides how the client interprets it (lobby / game / chat / toast).
 */
public record S2CStatePayload(String json) implements CustomPayload {
    public static final CustomPayload.Id<S2CStatePayload> ID =
            new CustomPayload.Id<>(Identifier.of("chessmod", "s2c_state"));

    public static final PacketCodec<RegistryByteBuf, S2CStatePayload> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, S2CStatePayload::json, S2CStatePayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
