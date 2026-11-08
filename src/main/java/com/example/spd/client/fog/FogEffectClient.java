package com.example.spd.client.fog;

import com.example.spd.Spd;
import com.lowdragmc.photon.client.fx.BlockEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

/** Renders the Photon fog pack at the server-selected chunk, on the client only. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class FogEffectClient {
    private static final ResourceLocation FX_ID = ResourceLocation.fromNamespaceAndPath("fog", "effect");

    @Nullable
    private static ResourceLocation requestedDimension;
    private static int requestedChunkX;
    private static int requestedChunkZ;
    @Nullable
    private static Level activeLevel;
    @Nullable
    private static BlockEffectExecutor activeExecutor;
    private static int activeChunkX;
    private static int activeChunkZ;
    @Nullable
    private static FX cachedFx;
    private static boolean fxLookupDone;
    private static boolean missingFxLogged;

    private FogEffectClient() {
    }

    public static void setFogChunk(ResourceLocation dimension, int chunkX, int chunkZ) {
        requestedDimension = dimension;
        requestedChunkX = chunkX;
        requestedChunkZ = chunkZ;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        ResourceLocation dimension = requestedDimension;
        if (minecraft.player == null || level == null) {
            requestedDimension = null;
            stop();
            return;
        }
        if (dimension == null || !dimension.equals(level.dimension().location())) {
            stop();
            return;
        }
        if (activeExecutor != null
                && activeLevel == level
                && activeChunkX == requestedChunkX
                && activeChunkZ == requestedChunkZ
                && isValid(activeExecutor)) {
            return;
        }
        stop();

        int blockX = (requestedChunkX << 4) + 8;
        int blockZ = (requestedChunkZ << 4) + 8;
        BlockPos heightmapOrigin = new BlockPos(blockX, level.getMinBuildHeight(), blockZ);
        BlockPos anchor = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, heightmapOrigin);
        if (!level.isLoaded(anchor)) {
            return;
        }
        FX fx = getFx();
        if (fx == null) {
            if (!missingFxLogged) {
                missingFxLogged = true;
                Spd.LOGGER.warn("Missing Photon2 fog effect {} (assets/fog/fx/effect.fx)", FX_ID);
            }
            return;
        }
        BlockEffectExecutor executor = new BlockEffectExecutor(fx, level, anchor);
        executor.setCheckState(false);
        executor.setAllowMulti(true);
        executor.start();
        activeLevel = level;
        activeExecutor = executor;
        activeChunkX = requestedChunkX;
        activeChunkZ = requestedChunkZ;
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() == activeLevel) {
            stop();
        }
    }

    private static FX getFx() {
        if (!fxLookupDone) {
            fxLookupDone = true;
            cachedFx = FXHelper.getFX(FX_ID);
        }
        return cachedFx;
    }

    private static boolean isValid(BlockEffectExecutor executor) {
        var runtime = executor.getRuntime();
        return runtime != null && runtime.isValid();
    }

    private static void stop() {
        if (activeExecutor != null) {
            var runtime = activeExecutor.getRuntime();
            if (runtime != null && runtime.isValid()) {
                runtime.destroy(true);
            }
        }
        activeExecutor = null;
        activeLevel = null;
    }
}
