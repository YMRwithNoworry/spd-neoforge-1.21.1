package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.BloodthirstSickleEntity;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.light.DynamicLight;
import com.lowdragmc.photon.client.light.PhotonLights;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Red Photon slash ribbons, pixel fragments, and dynamic lights for the sickle. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class BloodthirstSickleFx {
    private static final ResourceLocation TRAIL_FX_ID =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bloodthirst_sickle_trail");
    private static final Map<Entity, EntityEffectExecutor> ACTIVE_TRAILS = new IdentityHashMap<>();
    private static final Map<Entity, PhotonLights.Handle> ACTIVE_LIGHTS = new IdentityHashMap<>();
    private static final Map<Player, SlashState> ACTIVE_SLASHES = new IdentityHashMap<>();
    private static final Set<Player> PREVIOUS_SWINGING = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final int SLASH_DURATION_TICKS = 13;
    private static final double SLASH_RADIUS = 1.55D;
    private static final double SLASH_TRAIL_HEIGHT = 1.02D;
    private static final double SLASH_VERTICAL_TILT = 0.22D;
    private static final double HELD_TRAIL_HEIGHT = 1.74D;
    private static boolean missingFxLogged;

    private BloodthirstSickleFx() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            clear();
            return;
        }

        Set<Entity> trailSources = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Entity> lightSources = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Player player : level.players()) {
            boolean holdingSickle = holdsSickle(player);
            boolean swingingSickle = isSwingingSickle(player);
            boolean startsSwing = swingingSickle && PREVIOUS_SWINGING.add(player);
            if (!swingingSickle) {
                PREVIOUS_SWINGING.remove(player);
            }

            if (startsSwing) {
                stopTrail(player);
                ACTIVE_SLASHES.put(player, new SlashState(player.getYRot()));
            }

            SlashState slash = ACTIVE_SLASHES.get(player);
            if (slash != null) {
                float progress = slash.age / (float) (SLASH_DURATION_TICKS - 1);
                Vec3 slashOffset = getSlashOffset(player, slash, progress);
                ensureTrail(level, player, slashOffset,
                        getSlashRotation(slash, progress), 0.8F);
                spawnSlashFragments(level, player.getEyePosition().add(slashOffset), slash.startYaw, progress);
                trailSources.add(player);
                slash.age++;
                if (slash.age >= SLASH_DURATION_TICKS) {
                    drainTrail(player);
                    ACTIVE_SLASHES.remove(player);
                }
            } else if (holdingSickle) {
                ensureTrail(level, player, getWeaponOffset(player), getHeldWeaponRotation(player), 0.8F);
                trailSources.add(player);
            }

            if (holdingSickle || slash != null) {
                lightSources.add(player);
            }
        }

        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof BloodthirstSickleEntity)) {
                continue;
            }

            ensureTrail(level, entity, new Vec3(0.0D, -entity.getEyeHeight(), 0.0D),
                    getProjectileRotation(entity), 0.55F);
            trailSources.add(entity);
            lightSources.add(entity);
        }

        for (Entity entity : lightSources) {
            ensureLight(entity);
        }
        removeInactiveTrails(trailSources, level);
        removeInactiveLights(lightSources, level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clear();
        }
    }

    private static boolean holdsSickle(Player player) {
        return player.getMainHandItem().is(Spd.BLOODTHIRST_SICKLE.get())
                || player.getOffhandItem().is(Spd.BLOODTHIRST_SICKLE.get());
    }

    private static boolean isSwingingSickle(Player player) {
        if (!player.swinging) {
            return false;
        }
        boolean swingingMainHand = player.swingingArm == InteractionHand.MAIN_HAND;
        return swingingMainHand
                ? player.getMainHandItem().is(Spd.BLOODTHIRST_SICKLE.get())
                : player.getOffhandItem().is(Spd.BLOODTHIRST_SICKLE.get());
    }

    private static Vec3 getWeaponOffset(Player player) {
        boolean mainHand = player.getMainHandItem().is(Spd.BLOODTHIRST_SICKLE.get());
        double side = player.getMainArm() == HumanoidArm.RIGHT ? 1.0D : -1.0D;
        if (!mainHand) {
            side = -side;
        }

        double yaw = Math.toRadians(player.getYRot());
        double rightX = Math.cos(yaw);
        double rightZ = Math.sin(yaw);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        return new Vec3(
                rightX * side * 0.36D + forwardX * 0.16D,
                HELD_TRAIL_HEIGHT - player.getEyeHeight(),
                rightZ * side * 0.36D + forwardZ * 0.16D);
    }

    private static Vec3 getSlashOffset(Player player, SlashState slash, float progress) {
        double angle = Math.toRadians(slash.startYaw) + progress * Math.PI * 2.0D;
        double radius = SLASH_RADIUS + 0.08D * Math.sin(progress * Math.PI);
        double height = SLASH_TRAIL_HEIGHT - player.getEyeHeight()
                + SLASH_VERTICAL_TILT * Math.sin(angle);
        return new Vec3(radius * Math.cos(angle), height, radius * Math.sin(angle));
    }

    private static Quaternionf getSlashRotation(SlashState slash, float progress) {
        float tangentYaw = (float) (Math.toRadians(slash.startYaw) + progress * Math.PI * 2.0D
                + Math.PI * 0.5D);
        return new Quaternionf().rotationY(tangentYaw).rotateX((float) (Math.PI * 0.5D));
    }

    private static void spawnSlashFragments(ClientLevel level, Vec3 position, float startYaw, float progress) {
        double angle = Math.toRadians(startYaw) + progress * Math.PI * 2.0D;
        for (int index = 0; index < 2; index++) {
            boolean pink = level.random.nextBoolean();
            var blockState = (pink ? Blocks.PINK_CONCRETE : Blocks.RED_CONCRETE).defaultBlockState();
            double jitterX = (level.random.nextDouble() - 0.5D) * 0.28D;
            double jitterY = (level.random.nextDouble() - 0.5D) * 0.18D;
            double jitterZ = (level.random.nextDouble() - 0.5D) * 0.28D;
            double outwardSpeed = 0.025D + level.random.nextDouble() * 0.055D;
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, blockState),
                    position.x + jitterX, position.y + jitterY, position.z + jitterZ,
                    Math.cos(angle) * outwardSpeed + jitterX * 0.15D,
                    0.015D + level.random.nextDouble() * 0.035D,
                    Math.sin(angle) * outwardSpeed + jitterZ * 0.15D);
        }
    }

    private static Quaternionf getHeldWeaponRotation(Player player) {
        boolean mainHand = player.getMainHandItem().is(Spd.BLOODTHIRST_SICKLE.get());
        float side = mainHand == (player.getMainArm() == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
        float swing = player.getAttackAnim(1.0F);
        double movement = player.getDeltaMovement().horizontalDistanceSqr();
        float sweep = player.swinging
                ? (0.95F - 1.9F * swing) * side
                : movement > 0.0025D ? (float) Math.sin(player.tickCount * 0.55F) * 0.2F * side : 0.0F;
        return new Quaternionf()
                .rotationY((float) Math.toRadians(-player.getYRot()))
                .rotateZ(sweep);
    }

    private static Quaternionf getProjectileRotation(Entity entity) {
        Vec3 velocity = entity.getDeltaMovement();
        float yaw = (float) Math.atan2(velocity.x, velocity.z);
        float pitch = (float) Math.atan2(-velocity.y, velocity.horizontalDistance());
        float spin = entity.tickCount * 0.82F;
        return new Quaternionf().rotationY(yaw).rotateX(pitch).rotateZ(spin);
    }

    private static void ensureTrail(ClientLevel level, Entity entity, Vec3 offset,
                                    Quaternionf rotation, float scale) {
        EntityEffectExecutor executor = ACTIVE_TRAILS.get(entity);
        if (executor != null && isValid(executor)) {
            executor.setOffset(new Vector3f((float) offset.x, (float) offset.y, (float) offset.z));
            executor.getRuntime().getRoot().updateRotation(rotation);
            return;
        }
        if (executor != null) {
            stop(executor);
            ACTIVE_TRAILS.remove(entity);
        }

        FX fx = FXHelper.getFX(TRAIL_FX_ID);
        if (fx == null) {
            if (!missingFxLogged) {
                missingFxLogged = true;
                Spd.LOGGER.warn("Missing Photon2 sickle trail effect {}", TRAIL_FX_ID);
            }
            return;
        }

        executor = new EntityEffectExecutor(fx, level, entity, EntityEffectExecutor.AutoRotate.NONE);
        executor.setAllowMulti(true);
        executor.setOffset(new Vector3f((float) offset.x, (float) offset.y, (float) offset.z));
        executor.setScale(new Vector3f(scale, scale, scale));
        executor.start();
        if (isValid(executor)) {
            executor.getRuntime().getRoot().updateRotation(rotation);
            ACTIVE_TRAILS.put(entity, executor);
        }
    }

    private static boolean isValid(EntityEffectExecutor executor) {
        return executor.getRuntime() != null && executor.getRuntime().isValid();
    }

    private static void removeInactiveTrails(Set<Entity> active, ClientLevel level) {
        Iterator<Map.Entry<Entity, EntityEffectExecutor>> iterator = ACTIVE_TRAILS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Entity, EntityEffectExecutor> entry = iterator.next();
            Entity entity = entry.getKey();
            if (!active.contains(entity) || entity.isRemoved() || entity.level() != level) {
                if (entity instanceof Player && !entity.isRemoved() && entity.level() == level) {
                    drain(entry.getValue());
                } else {
                    stop(entry.getValue());
                }
                iterator.remove();
            }
        }
    }

    private static void ensureLight(Entity entity) {
        if (ACTIVE_LIGHTS.containsKey(entity)) {
            return;
        }

        DynamicLight light = new DynamicLight()
                .point()
                .color(1.0F, 0.08F, 0.22F)
                .intensity(1.8F)
                .range(4.5F)
                .sourceRadius(0.3F)
                .shadows(false)
                .volumetric(0.08F);
        double verticalOffset = entity instanceof Player ? -0.45D : -entity.getEyeHeight();
        ACTIVE_LIGHTS.put(entity, PhotonLights.attach(entity, light, new Vec3(0.0D, verticalOffset, 0.0D)));
    }

    private static void removeInactiveLights(Set<Entity> active, ClientLevel level) {
        Iterator<Map.Entry<Entity, PhotonLights.Handle>> iterator = ACTIVE_LIGHTS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Entity, PhotonLights.Handle> entry = iterator.next();
            Entity entity = entry.getKey();
            if (!active.contains(entity) || entity.isRemoved() || entity.level() != level) {
                entry.getValue().close();
                iterator.remove();
            }
        }
    }

    private static void stop(EntityEffectExecutor executor) {
        if (executor.getRuntime() != null && executor.getRuntime().isValid()) {
            executor.getRuntime().destroy(true);
        }
    }

    private static void stopTrail(Entity entity) {
        EntityEffectExecutor executor = ACTIVE_TRAILS.remove(entity);
        if (executor != null) {
            stop(executor);
        }
    }

    private static void drainTrail(Entity entity) {
        EntityEffectExecutor executor = ACTIVE_TRAILS.remove(entity);
        if (executor != null) {
            drain(executor);
        }
    }

    private static void drain(EntityEffectExecutor executor) {
        if (executor.getRuntime() != null && executor.getRuntime().isValid()) {
            executor.getRuntime().destroy(false);
        }
    }

    private static void clear() {
        ACTIVE_TRAILS.values().forEach(BloodthirstSickleFx::stop);
        ACTIVE_TRAILS.clear();
        ACTIVE_LIGHTS.values().forEach(PhotonLights.Handle::close);
        ACTIVE_LIGHTS.clear();
        ACTIVE_SLASHES.clear();
        PREVIOUS_SWINGING.clear();
    }

    private static final class SlashState {
        private final float startYaw;
        private int age;

        private SlashState(float startYaw) {
            this.startYaw = startYaw;
        }
    }
}
