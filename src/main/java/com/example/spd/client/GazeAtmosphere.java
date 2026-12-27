package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class GazeAtmosphere {
    private static PostChain ripple;
    private static int width, height;
    private static boolean failed;
    private static float despair, shock;
    private static Object world;

    private GazeAtmosphere() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (world != mc.level) {
            world = mc.level;
            despair = shock = 0;
            if (ripple != null) ripple.close();
            ripple = null;
            failed = false;
        }
        if (mc.player == null || mc.level == null || mc.isPaused()) return;
        float darkness = 0;
        shock = 0;
        for (var boss : mc.level.getEntitiesOfClass(ForgingGazeEntity.class, mc.player.getBoundingBox().inflate(64))) {
            if (!boss.isAlive()) continue;
            float strength = Mth.clamp((64 - boss.distanceTo(mc.player)) / 16, 0, 1);
            if (boss.phase() == ForgingGazeEntity.Phase.DESPAIR) darkness = Math.max(darkness, strength);
            shock = Math.max(shock, strength * (1 - (boss.tickCount - boss.lastShock) / 12F));
        }
        despair = Mth.approach(despair, darkness, .025F);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        if (despair <= 0 || event.getType() != FogType.NONE) return;
        float far = event.getFarPlaneDistance();
        event.setFarPlaneDistance(Mth.lerp(despair, far, Math.min(far, 58)));
        event.setNearPlaneDistance(Mth.lerp(despair, event.getNearPlaneDistance(), 3));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tint(ViewportEvent.ComputeFogColor event) {
        if (despair <= 0 || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        event.setRed(Mth.lerp(despair, event.getRed(), .22F));
        event.setGreen(Mth.lerp(despair, event.getGreen(), .045F));
        event.setBlue(Mth.lerp(despair, event.getBlue(), .08F));
    }

    private static float strength() {
        return shock * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles event) {
        float power = strength();
        if (power <= 0) return;
        float time = (float) (Minecraft.getInstance().level.getGameTime() + event.getPartialTick());
        event.setPitch(event.getPitch() + power * Mth.sin(time * 2.4F) * 1.25F);
        event.setRoll(event.getRoll() + power * Mth.cos(time * 1.8F) * 1.6F);
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || failed) return;
        var mc = Minecraft.getInstance();
        float power = strength();
        float shade = despair * mc.options.darknessEffectScale().get().floatValue();
        if (power <= 0 && shade <= 0) return;
        var screen = mc.getMainRenderTarget();
        try {
            if (ripple == null) {
                ripple = new PostChain(mc.getTextureManager(), mc.getResourceManager(), screen,
                        ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "shaders/post/gaze.json"));
                width = height = 0;
            }
            if (width != screen.width || height != screen.height) {
                width = screen.width;
                height = screen.height;
                ripple.resize(width, height);
            }
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.resetTextureMatrix();
            ripple.setUniform("Shock", power);
            ripple.setUniform("Despair", shade);
            ripple.process(event.getPartialTick().getGameTimeDeltaTicks());
        } catch (Exception ex) {
            failed = true;
            Spd.LOGGER.warn("Could not render forging gaze effects", ex);
        } finally {
            screen.bindWrite(true);
            RenderSystem.enableDepthTest();
        }
    }
}
