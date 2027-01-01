package com.example.spd.client.weather;

import com.example.spd.Spd;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class AcidRainClient {
    private static final ResourceLocation CLOUDS = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "acid_clouds");
    private static final int RADIUS = 13;
    private static final int SIDE = 2 * RADIUS + 1;
    private static final int[] FLOOR = new int[SIDE * SIDE];
    private static LocalPlayer observer;
    private static EntityEffectExecutor clouds;
    private static AcidRainSound rain;
    private static int originX, originZ;

    private AcidRainClient() {}

    public static boolean active(Minecraft mc) {
        return mc.level != null && mc.level.dimension() == Level.OVERWORLD && mc.player != null
                && mc.player.hasData(Spd.ACID_RAIN) && mc.player.getData(Spd.ACID_RAIN);
    }

    private static void clear() {
        if (rain != null) rain.stopNow();
        if (clouds != null && clouds.getRuntime() != null) {
            clouds.getRuntime().root.setSelfVisible(false);
            clouds.getRuntime().destroy(true);
        }
        clouds = null;
        rain = null;
        observer = null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (observer != mc.player || !active(mc)) {
            clear();
            if (!active(mc)) return;
        }
        if (mc.isPaused()) return;
        var camera = mc.gameRenderer.getMainCamera().getBlockPosition();
        if (observer == null || camera.getX() != originX + RADIUS || camera.getZ() != originZ + RADIUS
                || mc.level.getGameTime() % 5 == 0) {
            originX = camera.getX() - RADIUS;
            originZ = camera.getZ() - RADIUS;
            for (int i = 0; i < FLOOR.length; i++) {
                int x = originX + i % SIDE;
                int z = originZ + i / SIDE;
                FLOOR[i] = mc.level.hasChunk(x >> 4, z >> 4)
                        ? mc.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) : Integer.MAX_VALUE;
            }
        }
        observer = mc.player;
        if (rain == null) {
            rain = new AcidRainSound();
            mc.getSoundManager().play(rain);
        }
        rain.update(camera.getY() >= FLOOR[FLOOR.length / 2] ? 1 : .32F);
        if (clouds == null || clouds.getRuntime() == null || !clouds.getRuntime().isValid()) {
            var fx = FXHelper.getFX(CLOUDS);
            if (fx == null) return;
            clouds = new EntityEffectExecutor(fx, mc.level, observer, EntityEffectExecutor.AutoRotate.NONE);
            clouds.setForcedDeath(true);
            clouds.start();
        }
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        if (!active(Minecraft.getInstance()) || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        event.setRed(event.getRed() * .51F);
        event.setGreen(event.getGreen() * .53F);
        event.setBlue(event.getBlue() * .17F);
    }

    // One batch of camera-facing streaks. World-space phases keep rain fixed as the camera moves.
    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || observer == null) return;
        var mc = Minecraft.getInstance();
        if (!active(mc)) return;
        var camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());
        var matrix = event.getPoseStack().last().pose();
        float time = mc.level.getGameTime() % 24000 + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (int i = 0; i < FLOOR.length; i++) {
            float ground = (float)(FLOOR[i] - camera.y);
            if (ground > 10) continue;
            int cx = originX + i % SIDE;
            int cz = originZ + i / SIDE;
            int seed = Mth.murmurHash3Mixer(cx * 3129871 ^ cz * 116129781);
            float x = (float)(cx - camera.x) + ((seed & 255) + .5F) / 256;
            float z = (float)(cz - camera.z) + (((seed >>> 8) & 255) + .5F) / 256;
            float distance = Mth.sqrt(x * x + z * z);
            if (distance > RADIUS || distance < .55F) continue;
            float width = .018F / distance;
            float dx = -z * width;
            float dz = x * width;
            int alpha = (int)(162 * (1 - distance / RADIUS));
            int color = (alpha << 24) | 0xCBFF38;
            float phase = (seed >>> 16) / 65536F - time * .0625F;
            float y = Mth.frac(phase - (float)(camera.y / 10)) * 10;
            for (int j = -2; j <= 0; j++) {
                float bottom = y + 10 * j;
                float top = bottom + .72F;
                if (top <= ground || bottom > 10 || top < -10) continue;
                bottom = Math.max(ground, bottom);
                out.addVertex(matrix, x - dx, bottom, z - dz).setColor(color);
                out.addVertex(matrix, x + dx, bottom, z + dz).setColor(color);
                out.addVertex(matrix, x + dx, top, z + dz).setColor(0x00E7FF76);
                out.addVertex(matrix, x - dx, top, z - dz).setColor(0x00E7FF76);
            }
        }
        buffers.endBatch(RenderType.debugQuads());
    }
}
