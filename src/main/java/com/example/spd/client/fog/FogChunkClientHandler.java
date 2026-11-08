package com.example.spd.client.fog;

import com.example.spd.network.FogChunkPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Thin dedicated-server-safe bridge for the client-side fog effect. */
public final class FogChunkClientHandler {
    private FogChunkClientHandler() {
    }

    public static void handle(FogChunkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> FogEffectClient.setFogChunk(
                payload.dimension(), payload.chunkX(), payload.chunkZ()));
    }
}
