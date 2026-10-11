package com.example.spd.client;

import com.example.spd.network.DreamInterferencePayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Thin client-only payload bridge; rendering stays in DreamInterferenceClient. */
public final class DreamInterferenceClientHandler {
    private DreamInterferenceClientHandler() {}
    public static void handle(DreamInterferencePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> DreamInterferenceClient.onHit(payload.strikes()));
    }
}
