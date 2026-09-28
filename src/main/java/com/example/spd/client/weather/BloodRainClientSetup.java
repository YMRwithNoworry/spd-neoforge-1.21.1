package com.example.spd.client.weather;

import com.example.spd.Spd;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * 血雨视觉的装配点（client-only）。
 *
 * <p>四件事各挂一个事件：每 tick 推进模拟与音效、在天气阶段画雨丝、雾色/雾距、GUI 阶段画压边。
 * 退出世界时整体清空，避免把上一个世界的雨带进下一个。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BloodRainClientSetup {

    private BloodRainClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            NeoForge.EVENT_BUS.addListener(BloodRainClientSetup::onClientTick);
            NeoForge.EVENT_BUS.addListener(BloodRainClientSetup::onRenderLevel);
            NeoForge.EVENT_BUS.addListener(BloodRainAtmosphere::onComputeFogColor);
            NeoForge.EVENT_BUS.addListener(BloodRainAtmosphere::onRenderFog);
            NeoForge.EVENT_BUS.addListener(BloodRainClientSetup::onRenderGui);
            NeoForge.EVENT_BUS.addListener((LevelEvent.Unload unload) -> BloodRainClient.clear());
            BloodRainClientSelfTest.install();
        });
        Spd.LOGGER.info("[spd-weather] 血雨视觉已就绪（原版渲染：雨丝 + 溅射 + 雾 + 压边 + 循环雨声）");
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        BloodRainClient.tick(minecraft);
        BloodRainAtmosphere.tick();
        BloodRainClientSelfTest.tick(minecraft);
    }

    private static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            BloodRainAtmosphere.renderSkyVeil(event.getPoseStack(), event.getCamera());
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            return;
        }
        BloodRainRenderer.render(
                event.getPoseStack(),
                event.getCamera(),
                event.getPartialTick().getGameTimeDeltaPartialTick(true));
    }

    private static void onRenderGui(RenderGuiEvent.Post event) {
        BloodRainAtmosphere.renderVignette(event.getGuiGraphics());
    }
}
