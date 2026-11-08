package com.example.spd.network;

import com.example.spd.Spd;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers the per-player fog state payload. */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class FogChunkPayloads {
    private static final String VERSION = "1";

    private FogChunkPayloads() {
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION).optional();
        registrar.playToClient(
                FogChunkPayload.TYPE,
                FogChunkPayload.STREAM_CODEC,
                com.example.spd.client.fog.FogChunkClientHandler::handle);
    }
}
