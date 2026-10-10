package com.example.spd.network;

import net.minecraft.network.FriendlyByteBuf;

/** 只下发受击累积次数，不向客户端发送实体或任意位置数据。 */
public record DreamInterferencePayload(int strikes) {
    public static void encode(DreamInterferencePayload payload, FriendlyByteBuf buffer) { buffer.writeVarInt(payload.strikes); }
    public static DreamInterferencePayload decode(FriendlyByteBuf buffer) {
        return new DreamInterferencePayload(Math.max(0, Math.min(8, buffer.readVarInt())));
    }
}
