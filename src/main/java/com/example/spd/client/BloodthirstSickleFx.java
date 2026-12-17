package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.BloodthirstSickleEntity;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Vector3f;

/** Client-only pixel sparks and red flight light for the airborne, spinning sickle. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class BloodthirstSickleFx {
    private static final Map<Entity, PhotonLights.Handle> ACTIVE_LIGHTS = new IdentityHashMap<>();
    private static final Set<BloodthirstSickleEntity> PROJECTILES =
            Collections.newSetFromMap(new IdentityHashMap<>());
    private static final DustParticleOptions RED_DUST =
            new DustParticleOptions(new Vector3f(0.78F, 0.015F, 0.07F), 0.72F);
    private static final DustParticleOptions PINK_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.08F, 0.34F), 0.52F);
    private static final DustParticleOptions WHITE_HOT_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.36F, 0.66F), 0.34F);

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

            spawnFallbackTrail(level, sickle);
            activeSources.add(sickle);
        }

        for (Entity entity : activeSources) {
            ensureLight(entity);
        }
        removeInactiveLights(activeSources, level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clear();
        }
    }

    /** Adds visible pixel sparks around the custom rendered orbiting blade arcs. */
    private static void spawnFallbackTrail(ClientLevel level, BloodthirstSickleEntity sickle) {
        Vec3 center = sickle.position();
        Vec3 velocity = sickle.getDeltaMovement();
        Vector3f forward = velocity.lengthSqr() < 1.0E-5D
                ? new Vector3f(0.0F, 0.0F, 1.0F)
                : new Vector3f((float) velocity.x, (float) velocity.y, (float) velocity.z).normalize();
        Vector3f reference = Math.abs(forward.y) > 0.92F
                ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f right = new Vector3f(forward).cross(reference).normalize();
        Vector3f up = new Vector3f(right).cross(forward).normalize();
        float phase = sickle.tickCount * 0.28F;
        for (int index = 0; index < 14; index++) {
            float angle = phase + (float) (Math.PI * 2.0D * index / 14.0D)
                    + (level.random.nextFloat() - 0.5F) * 0.22F;
            float radius = index % 2 == 0 ? 0.90F : 1.16F;
            Vector3f local = new Vector3f(right).mul((float) Math.cos(angle) * radius)
                    .add(new Vector3f(up).mul((float) Math.sin(angle) * radius))
                    .add(new Vector3f(forward).mul((index % 2 == 0 ? 0.0F : 0.24F)
                            + (level.random.nextFloat() - 0.5F) * 0.20F));
            DustParticleOptions particle = switch (index % 5) {
                case 0 -> WHITE_HOT_DUST;
                case 1, 3 -> PINK_DUST;
                default -> RED_DUST;
            };
            double spread = level.random.nextDouble() * 0.11D;
            level.addParticle(particle,
                    center.x + local.x() + (level.random.nextDouble() - 0.5D) * spread,
                    center.y + local.y() + (level.random.nextDouble() - 0.5D) * spread,
                    center.z + local.z() + (level.random.nextDouble() - 0.5D) * spread,
                    local.x() * (0.035D + level.random.nextDouble() * 0.06D),
                    local.y() * (0.035D + level.random.nextDouble() * 0.06D),
                    local.z() * (0.035D + level.random.nextDouble() * 0.06D));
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

    private static void clear() {
        ACTIVE_LIGHTS.values().forEach(PhotonLights.Handle::close);
        ACTIVE_LIGHTS.clear();
        PROJECTILES.clear();
    }
}
