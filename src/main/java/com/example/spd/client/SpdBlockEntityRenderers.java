package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.client.renderer.DarkErosionReactionVesselRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpdBlockEntityRenderers {
    private SpdBlockEntityRenderers() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                Spd.DARK_EROSION_REACTION_VESSEL_BE.get(),
                DarkErosionReactionVesselRenderer::new);
    }
}
