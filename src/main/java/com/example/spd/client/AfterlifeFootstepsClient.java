package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.sound.SpdSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

/** Client-only water ripples and footsteps for the Afterlife's barrier floor. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class AfterlifeFootstepsClient {
    private static final ResourceLocation AFTERLIFE_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "afterlife");
    private static final DustParticleOptions INNER_RIPPLE =
            new DustParticleOptions(new Vector3f(0.72F, 0.30F, 0.38F), 0.46F);
    private static final DustParticleOptions OUTER_RIPPLE =
            new DustParticleOptions(new Vector3f(0.88F, 0.68F, 0.76F), 0.32F);
    private static final double STEP_DISTANCE = 0.82D;
    private static final int PARTICLES_PER_RING = 20;

    private static ClientLevel trackedLevel;
    private static double lastX;
    private static double lastZ;
    private static double distanceSinceStep;

    private AfterlifeFootstepsClient() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null
                || !level.dimension().location().equals(AFTERLIFE_ID)
                || !player.onGround()
                || player.isSpectator()
                || !level.getBlockState(player.getOnPos()).is(Blocks.BARRIER)) {
            resetTracking();
            return;
        }

        if (trackedLevel != level) {
            beginTracking(level, player);
            return;
        }

        double currentX = player.getX();
        double currentZ = player.getZ();
        double dx = currentX - lastX;
        double dz = currentZ - lastZ;
        lastX = currentX;
        lastZ = currentZ;
        double moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 1.25D) {
            distanceSinceStep = 0.0D;
            return;
        }
        distanceSinceStep += moved;
        if (distanceSinceStep >= STEP_DISTANCE) {
            distanceSinceStep -= STEP_DISTANCE;
            playFootstep(level, player);
            spawnRipple(level, player);
        }
    }

    private static void beginTracking(ClientLevel level, LocalPlayer player) {
        trackedLevel = level;
        lastX = player.getX();
        lastZ = player.getZ();
        distanceSinceStep = 0.0D;
    }

    private static void resetTracking() {
        trackedLevel = null;
        distanceSinceStep = 0.0D;
    }

    private static void playFootstep(ClientLevel level, LocalPlayer player) {
        level.playLocalSound(
                player.getX(),
                player.getY(),
                player.getZ(),
                SpdSounds.AFTERLIFE_WATER_STEP.get(),
                SoundSource.PLAYERS,
                0.68F,
                0.94F + level.random.nextFloat() * 0.12F,
                false);
    }

    private static void spawnRipple(ClientLevel level, LocalPlayer player) {
        double phase = level.random.nextDouble() * Math.PI * 2.0D;
        spawnRing(level, player, INNER_RIPPLE, 0.08D, 0.038D, phase);
        spawnRing(level, player, OUTER_RIPPLE, 0.24D, 0.024D, -phase * 0.6D);
    }

    private static void spawnRing(
            ClientLevel level,
            LocalPlayer player,
            DustParticleOptions particle,
            double radius,
            double expansionSpeed,
            double phase) {
        double y = player.getY() + 0.012D;
        for (int i = 0; i < PARTICLES_PER_RING; i++) {
            double angle = phase + Math.PI * 2.0D * i / PARTICLES_PER_RING;
            double directionX = Math.cos(angle);
            double directionZ = Math.sin(angle);
            level.addParticle(
                    particle,
                    player.getX() + directionX * radius,
                    y,
                    player.getZ() + directionZ * radius,
                    directionX * expansionSpeed,
                    0.002D,
                    directionZ * expansionSpeed);
        }
    }
}
