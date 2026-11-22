package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.GrudgeFlameTornadoEntity;
import com.example.spd.fx.GrudgeTornadoFxDispatcher;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** 管理贴地火焰龙卷风的 Photon2 客户端特效。 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GrudgeTornadoFx {
    private static final ResourceLocation FX_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "grudge_tornado");
    private static final Map<GrudgeFlameTornadoEntity, EntityEffectExecutor> ACTIVE = new IdentityHashMap<>();
    private static boolean missingFxLogged;

    private GrudgeTornadoFx() {
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "block/tornado_body")));
        event.register(ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "block/tornado_cap")));
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        GrudgeTornadoFxDispatcher.setHandler(GrudgeTornadoFx::tick);
        event.enqueueWork(() -> {
            NeoForge.EVENT_BUS.addListener(GrudgeTornadoFx::onClientTick);
            NeoForge.EVENT_BUS.addListener((LevelEvent.Unload unload) -> clear());
        });
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            clear();
            return;
        }
        Iterator<Map.Entry<GrudgeFlameTornadoEntity, EntityEffectExecutor>> iterator = ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<GrudgeFlameTornadoEntity, EntityEffectExecutor> entry = iterator.next();
            if (entry.getKey().isRemoved() || !entry.getKey().isAlive() || entry.getKey().level() != minecraft.level) {
                stop(entry.getValue());
                iterator.remove();
            }
        }
    }

    private static void tick(GrudgeFlameTornadoEntity tornado) {
        if (tornado.isRemoved() || !tornado.isAlive()) {
            stop(ACTIVE.remove(tornado));
            return;
        }

        EntityEffectExecutor executor = ACTIVE.get(tornado);
        if (executor != null && isValid(executor)) {
            return;
        }
        if (executor != null) {
            stop(executor);
            ACTIVE.remove(tornado);
        }

        FX fx = FXHelper.getFX(FX_ID);
        if (fx == null) {
            if (!missingFxLogged) {
                missingFxLogged = true;
                Spd.LOGGER.warn("Missing Photon2 flame tornado effect {}", FX_ID);
            }
            return;
        }

        // NONE keeps the funnel vertical; the entity's yaw only controls its travel direction.
        executor = new EntityEffectExecutor(fx, tornado.level(), tornado, EntityEffectExecutor.AutoRotate.NONE);
        executor.setAllowMulti(true);
        executor.setOffset(new Vector3f(0.0F, -tornado.getEyeHeight(), 0.0F));
        executor.setScale(0.75, 0.75, 0.75);
        executor.start();
        ACTIVE.put(tornado, executor);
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

    private static void clear() {
        ACTIVE.values().forEach(GrudgeTornadoFx::stop);
        ACTIVE.clear();
    }
}
