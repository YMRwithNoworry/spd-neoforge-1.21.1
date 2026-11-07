package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.client.renderer.AbyssalDrownedRenderer;
import com.example.spd.client.renderer.AbyssalErodedSilverfishRenderer;
import com.example.spd.client.renderer.BloodHandRenderer;
import com.example.spd.client.renderer.AcidGelSlimeRenderer;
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
        event.registerEntityRenderer(Spd.BLOOD_HAND.get(), BloodHandRenderer::new);
        event.registerEntityRenderer(Spd.MOLD_HUSK.get(), MoldHuskRenderer::new);
        event.registerEntityRenderer(Spd.ABYSSAL_DROWNED.get(), AbyssalDrownedRenderer::new);
        // 污海守卫：GeoEntityRenderer + 自发光层。漏登记会在进存档第一帧直接 NPE（见下面守卫者那条）。
        event.registerEntityRenderer(Spd.ACID_GEL_SLIME.get(), AcidGelSlimeRenderer::new);
        event.registerEntityRenderer(
                Spd.ABYSSAL_ERODED_SILVERFISH.get(),
                AbyssalErodedSilverfishRenderer::new);
        event.registerEntityRenderer(
                Spd.GRUDGE_REMAINS_CRAWLER.get(),
                GrudgeRemainsCrawlerRenderer::new);
        // 怨骸守卫者：渲染器早就写好了，但这里一直漏登记 —— 结果任何存档里只要有一只守卫者，
        // 客户端渲染它时就会 EntityRenderDispatcher NPE 崩掉（实测：进存档第一帧就崩）。
        event.registerEntityRenderer(Spd.GRUDGE_GUARDIAN.get(), GrudgeGuardianRenderer::new);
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
