package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.block.entity.DarkErosionReactionVesselBlockEntity;
import com.example.spd.sound.SpdSounds;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Maintains one looping processing sound for each nearby active reaction vessel. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class ReactionVesselProcessingSound {
    private static final double SOUND_RADIUS = 16.0D;
    private static final Map<BlockPos, ProcessingSound> ACTIVE_SOUNDS = new HashMap<>();

    private static ClientLevel trackedLevel;

    private ReactionVesselProcessingSound() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            stopAll();
            trackedLevel = null;
            return;
        }

        if (trackedLevel != level) {
            stopAll();
            trackedLevel = level;
        }

        Set<BlockPos> activePositions = findNearbyProcessingVessels(level, minecraft);
        for (BlockPos pos : activePositions) {
            if (!ACTIVE_SOUNDS.containsKey(pos)) {
                ProcessingSound sound = new ProcessingSound(pos);
                ACTIVE_SOUNDS.put(pos, sound);
                minecraft.getSoundManager().play(sound);
            }
        }

        Iterator<Map.Entry<BlockPos, ProcessingSound>> sounds = ACTIVE_SOUNDS.entrySet().iterator();
        while (sounds.hasNext()) {
            Map.Entry<BlockPos, ProcessingSound> entry = sounds.next();
            if (!activePositions.contains(entry.getKey())) {
                entry.getValue().stopNow();
                sounds.remove();
            }
        }
    }

    private static Set<BlockPos> findNearbyProcessingVessels(ClientLevel level, Minecraft minecraft) {
        Set<BlockPos> activePositions = new HashSet<>();
        double radiusSquared = SOUND_RADIUS * SOUND_RADIUS;
        double playerX = minecraft.player.getX();
        double playerY = minecraft.player.getY();
        double playerZ = minecraft.player.getZ();
        int minChunkX = Mth.floor((playerX - SOUND_RADIUS) / 16.0D);
        int maxChunkX = Mth.floor((playerX + SOUND_RADIUS) / 16.0D);
        int minChunkZ = Mth.floor((playerZ - SOUND_RADIUS) / 16.0D);
        int maxChunkZ = Mth.floor((playerZ + SOUND_RADIUS) / 16.0D);

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof DarkErosionReactionVesselBlockEntity vessel)
                            || !vessel.isProcessing()) {
                        continue;
                    }

                    BlockPos pos = vessel.getBlockPos();
                    double dx = playerX - (pos.getX() + 0.5D);
                    double dy = playerY - (pos.getY() + 0.5D);
                    double dz = playerZ - (pos.getZ() + 0.5D);
                    if (dx * dx + dy * dy + dz * dz <= radiusSquared) {
                        activePositions.add(pos.immutable());
                    }
                }
            }
        }

        return activePositions;
    }

    private static void stopAll() {
        for (ProcessingSound sound : ACTIVE_SOUNDS.values()) {
            sound.stopNow();
        }
        ACTIVE_SOUNDS.clear();
    }

    private static final class ProcessingSound extends AbstractTickableSoundInstance {
        private boolean stopped;

        private ProcessingSound(BlockPos pos) {
            super(SpdSounds.REACTION_VESSEL_PROCESSING.get(), SoundSource.BLOCKS, RandomSource.create());
            this.looping = true;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
            this.x = pos.getX() + 0.5D;
            this.y = pos.getY() + 0.5D;
            this.z = pos.getZ() + 0.5D;
            this.volume = 0.65F;
            this.pitch = 1.0F;
        }

        private void stopNow() {
            stopped = true;
        }

        @Override
        public void tick() {
        }

        @Override
        public boolean isStopped() {
            return stopped;
        }
    }
}
