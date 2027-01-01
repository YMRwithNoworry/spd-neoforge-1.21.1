package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.NewbornBlackHoleEntity;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class NewbornBlackHoleFx {
    private static final ResourceLocation FX_ID = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_black_hole");
    private static final Map<NewbornBlackHoleEntity, EntityEffectExecutor> ACTIVE = new IdentityHashMap<>();
    private static boolean missingLogged;

    private NewbornBlackHoleFx() {}

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() || !(event.getEntity() instanceof NewbornBlackHoleEntity blackHole)
                || ACTIVE.containsKey(blackHole)) {
            return;
        }
        var fx = FXHelper.getFX(FX_ID);
        if (fx == null) {
            if (!missingLogged) {
                missingLogged = true;
                Spd.LOGGER.warn("Missing Photon effect {}", FX_ID);
            }
            return;
        }
        var executor = new EntityEffectExecutor(fx, blackHole.level(), blackHole, EntityEffectExecutor.AutoRotate.NONE);
        executor.setAllowMulti(true);
        if (blackHole.isFromSpear()) {
            executor.setScale(0.5D, 0.5D, 0.5D);
        }
        executor.start();
        ACTIVE.put(blackHole, executor);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        ACTIVE.entrySet().removeIf(entry -> {
            var blackHole = entry.getKey();
            if (blackHole.isRemoved() || blackHole.level() != level) {
                stop(entry.getValue());
                return true;
            }
            if (blackHole.isFromSpear()) {
                float scale = blackHole.getSpearVisualScale();
                var runtime = entry.getValue().getRuntime();
                if (runtime != null && runtime.isValid()) {
                    runtime.root.updateScale(new Vector3f(scale));
                }
            }
            return false;
        });
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            ACTIVE.values().forEach(NewbornBlackHoleFx::stop);
            ACTIVE.clear();
        }
    }

    private static void stop(EntityEffectExecutor executor) {
        var runtime = executor.getRuntime();
        if (runtime != null && runtime.isValid()) {
            runtime.destroy(true);
        }
    }
}
