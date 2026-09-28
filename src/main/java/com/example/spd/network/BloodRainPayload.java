package com.example.spd.network;

import com.example.spd.Spd;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：血雨天气的开与关。
 *
 * <p>只发两个数：在下雨没有、强度多少。血雨的视觉完全由客户端自己算（见
 * {@code client/weather}），所以包里不需要坐标、方向这些技能包才需要的东西 —— 雨在世界里到处都下，
 * 每个客户端只画自己身边那一块。</p>
 *
 * <p>这个类是通用代码：专用服务器会加载它，但处理函数必须是一个「零字段的薄壳」
 * （见 {@code client/weather/BloodRainClientHandler} 的注释：注册时会解析方法引用，被引用的类
 * 在服务器上也会被加载校验，一旦链到客户端类服务器就起不来）。</p>
 *
 * @param active    是否正在下血雨
 * @param intensity 强度倍率（0～2）
 */
public record BloodRainPayload(boolean active, float intensity) implements CustomPacketPayload {

    public static final ResourceLocation TYPE_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "blood_rain");

    public static final StreamCodec<FriendlyByteBuf, BloodRainPayload> STREAM_CODEC =
            CustomPacketPayload.codec(BloodRainPayload::write, BloodRainPayload::read);

    public static final CustomPacketPayload.Type<BloodRainPayload> TYPE =
            new CustomPacketPayload.Type<>(TYPE_ID);

    private static void write(BloodRainPayload payload, FriendlyByteBuf buf) {
        buf.writeBoolean(payload.active);
        buf.writeFloat(payload.intensity);
    }

    private static BloodRainPayload read(FriendlyByteBuf buf) {
        return new BloodRainPayload(buf.readBoolean(), buf.readFloat());
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
