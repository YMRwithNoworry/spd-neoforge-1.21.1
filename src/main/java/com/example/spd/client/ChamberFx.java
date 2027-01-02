package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.CloneEnergy;
import com.example.spd.entity.CloningChamber;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.lowdragmc.photon.client.light.DynamicLightManager;
import com.lowdragmc.photon.client.light.LightProvider;
import com.lowdragmc.photon.client.light.LightSink;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class ChamberFx implements LightProvider {
    private static final Map<Entity, ChamberFx> ACTIVE = new IdentityHashMap<>();
    private final Entity anchor;
    private EntityEffectExecutor light;
    private EntityEffectExecutor shell;
    private float scale = .55F;

    private ChamberFx(Entity anchor) {
        this.anchor = anchor;
        if (anchor instanceof CloningChamber) DynamicLightManager.addProvider(anchor.level(), this);
    }

    @Override
    public void submitLights(LightSink sink, float partial) {
        if (!valid(light)) return;
        float glow = scale + .045F * (float) Math.sin((anchor.tickCount + partial) * .095);
        sink.next().point().at(anchor.getX(), anchor.getY() + 1.85, anchor.getZ())
                .color(.035F, .45F, 1).intensity(1.8F * glow * glow).range(4).sourceRadius(.6F).shadows(false);
    }

    private void dispose() {
        close();
        if (anchor instanceof CloningChamber) DynamicLightManager.removeProvider(anchor.level(), this);
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        var entity = event.getEntity();
        if (event.getLevel().isClientSide() && (entity instanceof CloningChamber || entity instanceof CloneEnergy)) {
            ACTIVE.computeIfAbsent(entity, ChamberFx::new);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) return;
        var fx = ACTIVE.remove(event.getEntity());
        if (fx != null) fx.dispose();
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            ACTIVE.values().forEach(ChamberFx::dispose);
            ACTIVE.clear();
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var viewer = Minecraft.getInstance().player;
        if (viewer == null) return;
        for (var effect : ACTIVE.values()) {
            if (effect.anchor.isAlive() && effect.anchor.distanceToSqr(viewer) < 64 * 64) effect.update();
            else effect.close();
        }
    }

    private void update() {
        if (anchor instanceof CloneEnergy) {
            if (!valid(light)) light = start("clone_energy", 0);
            return;
        }
        var machine = (CloningChamber) anchor;
        if (machine.shield() > 0) {
            if (!valid(shell)) shell = start("chamber_shield", 0);
        } else if (shell != null) {
            stop(shell);
            shell = null;
        }
        if (!valid(light)) light = start("chamber_core", .35F);
        float target = switch (machine.phase()) {
            case IDLE -> .56F;
            case CHARGE -> .94F;
            case RELEASE -> 1.28F;
        };
        scale += (target - scale) * .22F;
        if (valid(light)) {
            float breathing = .045F * (float) Math.sin(machine.tickCount * .095);
            light.getRuntime().root.updateScale(new Vector3f(scale + breathing, Math.min(1, scale + .22F), scale));
        }
    }

    private EntityEffectExecutor start(String name, float height) {
        var fx = FXHelper.getFX(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, name));
        if (fx == null) return null;
        var executor = new EntityEffectExecutor(fx, anchor.level(), anchor, EntityEffectExecutor.AutoRotate.NONE);
        executor.setOffset(new Vector3f(0, height, 0));
        executor.setAllowMulti(true);
        executor.setForcedDeath(true);
        executor.start();
        return executor;
    }

    private static boolean valid(EntityEffectExecutor executor) {
        return executor != null && executor.getRuntime() != null && executor.getRuntime().isValid();
    }

    private static void stop(EntityEffectExecutor executor) {
        if (valid(executor)) executor.getRuntime().destroy(true);
    }

    private void close() {
        stop(light);
        stop(shell);
        light = shell = null;
    }
}
