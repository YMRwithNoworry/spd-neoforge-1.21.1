package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.BloodthirstSickleEntity;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.light.DynamicLight;
import com.lowdragmc.photon.client.light.PhotonLights;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Vector3f;

/** Client-side Photon trails and red dynamic lights for the sickle and its throw. */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class BloodthirstSickleFx {
    private static final ResourceLocation MOVEMENT_FX = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID, "bloodthirst_sickle_movement");
    private static final ResourceLocation FLIGHT_FX = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID, "bloodthirst_sickle_flight");
    private static final Vec3 PLAYER_OFFSET = new Vec3(0.25D, 1.1D, 0.0D);
    private static final Map<Entity, ActiveEffect> ACTIVE = new IdentityHashMap<>();
    private static final Set<ResourceLocation> MISSING_FX_LOGGED = new HashSet<>();

    private BloodthirstSickleFx() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            clear();
            return;
        }

        Set<Entity> desired = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Player player : level.players()) {
            if (holdsSickle(player) && player.getDeltaMovement().lengthSqr() > 0.0025D) {
                desired.add(player);
                ensureEffect(player, MOVEMENT_FX, PLAYER_OFFSET, 1.0D, 5.0F);
            }
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof BloodthirstSickleEntity) {
                desired.add(entity);
                ensureEffect(entity, FLIGHT_FX, Vec3.ZERO, 1.0D, 5.5F);
            }
        }

        Iterator<Map.Entry<Entity, ActiveEffect>> iterator = ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Entity, ActiveEffect> entry = iterator.next();
            Entity entity = entry.getKey();
            if (!desired.contains(entity) || entity.isRemoved() || entity.level() != level) {
                stop(entry.getValue());
                iterator.remove();
            }
        }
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

    private static void ensureEffect(Entity entity, ResourceLocation fxId, Vec3 offset, double scale, float lightRange) {
        ActiveEffect current = ACTIVE.get(entity);
        if (current != null && current.fxId().equals(fxId) && isValid(current.executor())) {
            return;
        }
        if (current != null) {
            stop(current);
            ACTIVE.remove(entity);
        }

        FX fx = FXHelper.getFX(fxId);
        if (fx == null) {
            if (MISSING_FX_LOGGED.add(fxId)) {
                Spd.LOGGER.warn("Missing Photon2 effect {}", fxId);
            }
            return;
        }

        EntityEffectExecutor executor = new EntityEffectExecutor(
                fx, entity.level(), entity, EntityEffectExecutor.AutoRotate.NONE);
        executor.setAllowMulti(true);
        executor.setOffset(new Vector3f((float) offset.x, (float) offset.y, (float) offset.z));
        executor.setScale(scale, scale, scale);
        executor.start();

        DynamicLight light = new DynamicLight()
                .point()
                .color(0.95F, 0.025F, 0.12F)
                .intensity(2.0F)
                .range(lightRange)
                .sourceRadius(0.3F)
                .shadows(false)
                .volumetric(0.08F);
        PhotonLights.Handle lightHandle = PhotonLights.attach(entity, light, offset);
        ACTIVE.put(entity, new ActiveEffect(fxId, executor, lightHandle));
    }

    private static boolean isValid(EntityEffectExecutor executor) {
        return executor.getRuntime() != null && executor.getRuntime().isValid();
    }

    private static void stop(ActiveEffect active) {
        var runtime = active.executor().getRuntime();
        if (runtime != null && runtime.isValid()) {
            runtime.destroy(true);
        }
        active.lightHandle().close();
    }

    private static void clear() {
        ACTIVE.values().forEach(BloodthirstSickleFx::stop);
        ACTIVE.clear();
    }

    private record ActiveEffect(ResourceLocation fxId, EntityEffectExecutor executor,
                                PhotonLights.Handle lightHandle) {
    }
}
