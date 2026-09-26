package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.client.renderer.AbyssalDrownedRenderer;
import com.example.spd.client.renderer.AbyssalErodedSilverfishRenderer;
import com.example.spd.client.renderer.AwakenedGrievewraithRenderer;
import com.example.spd.client.renderer.CrimsonRipperRenderer;
import com.example.spd.client.renderer.DarkErosionReactionVesselRenderer;
import com.example.spd.client.renderer.GrievewraithRenderer;
import com.example.spd.client.renderer.GrudgeFleshChunkRenderer;
import com.example.spd.client.renderer.GrudgeGuardianRenderer;
import com.example.spd.client.renderer.GrudgeRemainsCrawlerRenderer;
import com.example.spd.client.renderer.MoldHuskRenderer;
import com.example.spd.client.renderer.MoldZombieRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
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
        event.registerEntityRenderer(Spd.MOLD_ZOMBIE.get(), MoldZombieRenderer::new);
        event.registerEntityRenderer(Spd.MOLD_HUSK.get(), MoldHuskRenderer::new);
        event.registerEntityRenderer(Spd.ABYSSAL_DROWNED.get(), AbyssalDrownedRenderer::new);
        event.registerEntityRenderer(
                Spd.ABYSSAL_ERODED_SILVERFISH.get(),
                AbyssalErodedSilverfishRenderer::new);
        event.registerEntityRenderer(
                Spd.GRUDGE_REMAINS_CRAWLER.get(),
                GrudgeRemainsCrawlerRenderer::new);
        event.registerEntityRenderer(
                Spd.GRUDGE_FLESH_CHUNK.get(),
                GrudgeFleshChunkRenderer::new);
        event.registerEntityRenderer(Spd.GRIEVEWRAITH.get(), GrievewraithRenderer::new);
        event.registerEntityRenderer(
                Spd.AWAKENED_GRIEVEWRAITH.get(),
                AwakenedGrievewraithRenderer::new);
        event.registerEntityRenderer(Spd.CRIMSON_RIPPER.get(), CrimsonRipperRenderer::new);
        event.registerEntityRenderer(Spd.CRIMSON_SPIT.get(), context -> new ThrownItemRenderer<>(context));
        event.registerBlockEntityRenderer(
                Spd.DARK_EROSION_REACTION_VESSEL_BE.get(),
                DarkErosionReactionVesselRenderer::new);
    }
}
