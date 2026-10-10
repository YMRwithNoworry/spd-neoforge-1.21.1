package com.example.spd.network;

import net.minecraft.network.FriendlyByteBuf;

/** 服务端下发的血雨状态；不携带任何客户端类型。 */
public record BloodRainPayload(boolean active, float intensity) {
    public static void encode(BloodRainPayload payload, FriendlyByteBuf buf) {
        buf.writeBoolean(payload.active());
        buf.writeFloat(payload.intensity());
    }
    public static BloodRainPayload decode(FriendlyByteBuf buf) {
        return new BloodRainPayload(buf.readBoolean(), buf.readFloat());
    }
}
