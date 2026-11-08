package com.example.spd.network;

import com.example.spd.Spd;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-selected fog chunk for the player's current dimension. */
public record FogChunkPayload(ResourceLocation dimension, int chunkX, int chunkZ) implements CustomPacketPayload {
    public static final Type<FogChunkPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "fog_chunk"));
    public static final StreamCodec<FriendlyByteBuf, FogChunkPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeResourceLocation(payload.dimension());
                buffer.writeInt(payload.chunkX());
                buffer.writeInt(payload.chunkZ());
            },
            buffer -> new FogChunkPayload(buffer.readResourceLocation(), buffer.readInt(), buffer.readInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
