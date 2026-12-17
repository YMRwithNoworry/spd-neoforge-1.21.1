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
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Client-only Photon trail and light for the airborne, spinning sickle. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class BloodthirstSickleFx {
    private static final ResourceLocation TRAIL_FX_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bloodthirst_sickle_trail");
    private static final Map<Entity, EntityEffectExecutor> ACTIVE_TRAILS = new IdentityHashMap<>();
    private static final Map<Entity, PhotonLights.Handle> ACTIVE_LIGHTS = new IdentityHashMap<>();
    private static final Set<BloodthirstSickleEntity> PROJECTILES =
            Collections.newSetFromMap(new IdentityHashMap<>());
    private static final DustParticleOptions RED_DUST =
            new DustParticleOptions(new Vector3f(0.78F, 0.015F, 0.07F), 0.72F);
    private static final DustParticleOptions PINK_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.08F, 0.34F), 0.52F);
    private static boolean missingFxLogged;

    private BloodthirstSickleFx() {
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof BloodthirstSickleEntity sickle) {
            PROJECTILES.add(sickle);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            clear();
            return;
        }

        // Keep this fallback for projectiles that were already present when the client listener loaded.
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof BloodthirstSickleEntity sickle) {
                PROJECTILES.add(sickle);
            }
        }

        Set<Entity> activeSources = Collections.newSetFromMap(new IdentityHashMap<>());
        Iterator<BloodthirstSickleEntity> projectiles = PROJECTILES.iterator();
        while (projectiles.hasNext()) {
            BloodthirstSickleEntity sickle = projectiles.next();
            if (sickle.isRemoved() || sickle.level() != level) {
                projectiles.remove();
                continue;
            }

            Quaternionf rotation = getProjectileRotation(sickle);
            ensureTrail(level, sickle, Vec3.ZERO, rotation, 0.92F);
            spawnFallbackTrail(level, sickle, rotation);
            activeSources.add(sickle);
        }

        for (Entity entity : activeSources) {
            ensureLight(entity);
        }
        removeInactiveTrails(activeSources, level);
        removeInactiveLights(activeSources, level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clear();
        }
    }

    private static Quaternionf getProjectileRotation(Entity entity) {
        Vec3 velocity = entity.getDeltaMovement();
        float yaw;
        float pitch;
        if (velocity.lengthSqr() < 1.0E-5D) {
            yaw = (float) Math.toRadians(entity.getYRot());
            pitch = (float) Math.toRadians(-entity.getXRot());
        } else {
            yaw = (float) Math.atan2(velocity.x, velocity.z);
            pitch = (float) Math.atan2(-velocity.y, velocity.horizontalDistance());
        }
        float spin = entity.tickCount * 0.82F;
        return new Quaternionf().rotationY(yaw).rotateX(pitch).rotateZ(spin);
    }

    /** Adds a small world-space fallback so the moving blade remains readable if Photon is still loading. */
    private static void spawnFallbackTrail(ClientLevel level, BloodthirstSickleEntity sickle,
                                           Quaternionf rotation) {
        Vec3 center = sickle.position();
        for (int index = -4; index <= 4; index++) {
            float localX = index * 0.22F;
            Vector3f local = new Vector3f(localX, 0.0F, 0.0F).rotate(rotation);
            DustParticleOptions particle = (index & 1) == 0 ? RED_DUST : PINK_DUST;
            double jitter = level.random.nextDouble() * 0.045D;
            level.addParticle(particle,
                    center.x + local.x() + (level.random.nextDouble() - 0.5D) * jitter,
                    center.y + local.y() + (level.random.nextDouble() - 0.5D) * jitter,
                    center.z + local.z() + (level.random.nextDouble() - 0.5D) * jitter,
                    local.x() * 0.015D, local.y() * 0.015D, local.z() * 0.015D);
        }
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
                stop(entry.getValue());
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
                .color(1.0F, 0.03F, 0.16F)
                .intensity(2.4F)
                .range(4.5F)
                .sourceRadius(0.24F)
                .shadows(false)
                .volumetric(0.08F);
        ACTIVE_LIGHTS.put(entity, PhotonLights.attach(entity, light, Vec3.ZERO));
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

    private static void clear() {
        ACTIVE_TRAILS.values().forEach(BloodthirstSickleFx::stop);
        ACTIVE_TRAILS.clear();
        ACTIVE_LIGHTS.values().forEach(PhotonLights.Handle::close);
        ACTIVE_LIGHTS.clear();
        PROJECTILES.clear();
    }
}
