package com.example.spd.network;

import com.example.spd.Spd;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 技能特效网络包的登记（通用代码，专用服务器也会加载）。
 *
 * <p>只有一条链路：S2C 的 {@link SkillVfxPayload}。客户端收到后交给 {@link SkillVfxDispatcher}，
 * 由客户端实现去播 Photon2 特效；服务端<b>不认识</b>也不加载任何 Photon2 类。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SkillVfxPayloads {

    private static final String VERSION = "1";

    private SkillVfxPayloads() {
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION).optional();
        // handler 是客户端类：NeoForge 只在包真正到达客户端时才解析它，
        // 专用服务器既不会加载也不会因此崩溃（与已有的 EyeFxDispatcher 同一模式）。
        registrar.playToClient(
                SkillVfxPayload.TYPE, SkillVfxPayload.STREAM_CODEC, com.example.spd.client.vfx.VfxClientHandler::handle);
    }
}
