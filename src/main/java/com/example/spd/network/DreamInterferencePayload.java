package com.example.spd.network;

import com.example.spd.Spd;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 只下发受击累积次数，不向客户端发送实体或任意位置数据。 */
public record DreamInterferencePayload(int strikes) implements CustomPacketPayload {
    public static final Type<DreamInterferencePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "dream_interference"));
    public static final StreamCodec<FriendlyByteBuf, DreamInterferencePayload> STREAM_CODEC =
            StreamCodec.of((buffer, payload) -> buffer.writeVarInt(payload.strikes),
                    buffer -> new DreamInterferencePayload(Math.max(0, Math.min(8, buffer.readVarInt()))));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
