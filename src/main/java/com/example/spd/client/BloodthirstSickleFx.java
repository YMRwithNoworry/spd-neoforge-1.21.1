package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.BloodthirstSickleEntity;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.light.DynamicLight;
import com.lowdragmc.photon.client.light.PhotonLights;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

/** Client-only Photon slash ribbon and red flight light for the airborne, spinning sickle. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class BloodthirstSickleFx {
    private static final ResourceLocation FX_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bloodthirst_sickle_trail");
    private static final Map<BloodthirstSickleEntity, EntityEffectExecutor> ACTIVE_EFFECTS =
            new IdentityHashMap<>();
    private static final Map<Entity, PhotonLights.Handle> ACTIVE_LIGHTS = new IdentityHashMap<>();
    private static boolean missingFxLogged;

    private BloodthirstSickleFx() {
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof BloodthirstSickleEntity sickle) {
            ensureEffect(sickle);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            clear();
            return;
        }

        // Also cover projectiles that existed before the client listener loaded.
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof BloodthirstSickleEntity sickle) {
                ensureEffect(sickle);
            }
        }

        Iterator<Map.Entry<BloodthirstSickleEntity, EntityEffectExecutor>> projectiles =
                ACTIVE_EFFECTS.entrySet().iterator();
        while (projectiles.hasNext()) {
            Map.Entry<BloodthirstSickleEntity, EntityEffectExecutor> entry = projectiles.next();
            BloodthirstSickleEntity sickle = entry.getKey();
            if (sickle.isRemoved() || sickle.level() != level) {
                stop(entry.getValue());
                projectiles.remove();
                continue;
            }
        }

        for (BloodthirstSickleEntity sickle : ACTIVE_EFFECTS.keySet()) {
            ensureLight(sickle);
        }
        removeInactiveLights(ACTIVE_EFFECTS.keySet(), level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clear();
        }
    }

    private static void ensureEffect(BloodthirstSickleEntity sickle) {
        EntityEffectExecutor current = ACTIVE_EFFECTS.get(sickle);
        if (current != null && isValid(current)) {
            return;
        }
        if (current != null) {
            stop(current);
            ACTIVE_EFFECTS.remove(sickle);
        }

        FX fx = FXHelper.getFX(FX_ID);
        if (fx == null) {
            if (!missingFxLogged) {
                missingFxLogged = true;
                Spd.LOGGER.warn("Missing Photon2 sickle effect {}", FX_ID);
            }
            return;
        }

        EntityEffectExecutor executor = new EntityEffectExecutor(
                fx, sickle.level(), sickle, EntityEffectExecutor.AutoRotate.LOOK);
        executor.setAllowMulti(true);
        executor.setScale(0.9, 0.9, 0.9);
        executor.start();
        if (executor.getRuntime() != null && executor.getRuntime().isValid()) {
            ACTIVE_EFFECTS.put(sickle, executor);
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

    private static void removeInactiveLights(Iterable<? extends Entity> active, ClientLevel level) {
        java.util.Set<Entity> activeSet = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (Entity entity : active) {
            activeSet.add(entity);
        }
        Iterator<Map.Entry<Entity, PhotonLights.Handle>> iterator = ACTIVE_LIGHTS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Entity, PhotonLights.Handle> entry = iterator.next();
            Entity entity = entry.getKey();
            if (!activeSet.contains(entity) || entity.isRemoved() || entity.level() != level) {
                entry.getValue().close();
                iterator.remove();
            }
        }
    }

    private static void clear() {
        ACTIVE_LIGHTS.values().forEach(PhotonLights.Handle::close);
        ACTIVE_LIGHTS.clear();
        ACTIVE_EFFECTS.values().forEach(BloodthirstSickleFx::stop);
        ACTIVE_EFFECTS.clear();
    }

    private static boolean isValid(EntityEffectExecutor executor) {
        return executor.getRuntime() != null && executor.getRuntime().isValid();
    }

    private static void stop(@Nullable EntityEffectExecutor executor) {
        if (executor == null || executor.getRuntime() == null || !executor.getRuntime().isValid()) {
            return;
        }
        executor.getRuntime().destroy(true);
    }
}
