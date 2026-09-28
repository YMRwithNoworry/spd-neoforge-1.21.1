package com.example.spd.network;

import com.example.spd.Spd;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：血雨天气的开关。
 *
 * <p>只发两个数：是否在下、强度。客户端据此在<b>自己身边</b>铺一层雨幕（雨幕跟着本地玩家，
 * 而不是跟着某个施法者），所以这条链路与技能特效完全分开 —— 技能包是"谁在哪里放了什么"，
 * 天气包是"这个世界现在什么天气"。</p>
 *
 * <p>这个类是通用代码：专用服务器会加载它，真正的播放通过
 * {@link com.example.spd.fx.BloodRainFxDispatcher} 间接转发。</p>
 *
 * @param active    是否正在下血雨
 * @param intensity 强度倍率（0～2，客户端据此缩放雨幕密度与屏幕效果）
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
