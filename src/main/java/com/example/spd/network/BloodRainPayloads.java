package com.example.spd.network;

import com.example.spd.Spd;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 血雨天气网络包的登记（通用代码，专用服务器也会加载）。
 *
 * <p>与技能特效同一条约束：handler 是客户端类，NeoForge 只在包真正到达客户端时才解析它，
 * 专用服务器既不会加载也不会因此崩溃。</p>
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
                com.example.spd.client.vfx.BloodRainClientHandler::handle);
    }
}
