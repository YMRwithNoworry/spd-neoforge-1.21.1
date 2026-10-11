package com.example.spd.network;

import com.example.spd.Spd;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 血雨天气包的登记（通用代码，专用服务器也会加载）。
 *
 * <p>handler 是客户端类，NeoForge 只在包真正到达客户端时才解析它 —— 前提是被引用的那个类足够薄
 * （见 {@code BloodRainClientHandler}），否则专用服务器会在注册阶段就把 Photon2 时代的
 * {@code ClientLevel} 一起链进来。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class BloodRainPayloads {

    private static final String VERSION = "1";

    private BloodRainPayloads() {
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION).optional();
        registrar.playToClient(
                BloodRainPayload.TYPE,
                BloodRainPayload.STREAM_CODEC,
                com.example.spd.client.weather.BloodRainClientHandler::handle);
        registrar.playToClient(
                DreamInterferencePayload.TYPE,
                DreamInterferencePayload.STREAM_CODEC,
                com.example.spd.client.DreamInterferenceClientHandler::handle);
    }
}
