package com.example.spd.network;

import com.example.spd.Spd;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** 血雨只允许服务端向客户端同步，处理在客户端主线程执行。 */
public final class BloodRainPayloads {
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Spd.MOD_ID, "weather"), () -> "1", "1"::equals, "1"::equals);
    private BloodRainPayloads() {}
    public static void register() {
        CHANNEL.messageBuilder(GuidebookPayload.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((payload, buffer) -> {})
                .decoder(buffer -> new GuidebookPayload())
                .consumerMainThread((payload, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.spd.client.SpdGuidebookScreen.open());
                    context.get().setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(BloodRainPayload.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BloodRainPayload::encode)
                .decoder(BloodRainPayload::decode)
                .consumerMainThread((payload, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                            com.example.spd.client.weather.BloodRainClientHandler.handle(payload));
                    context.get().setPacketHandled(true);
                }).add();
    }
}
