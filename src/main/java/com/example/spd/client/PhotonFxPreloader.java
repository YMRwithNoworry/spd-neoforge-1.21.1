package com.example.spd.client;

import com.example.spd.Spd;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PhotonFxPreloader {
    private static final ResourceLocation TRAILER = ResourceLocation.fromNamespaceAndPath("trailer", "fx/trailer.fx");

    private PhotonFxPreloader() {}

    @SubscribeEvent
    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new SimplePreparableReloadListener<List<ResourceLocation>>() {
            @Override
            protected List<ResourceLocation> prepare(ResourceManager manager, ProfilerFiller profiler) {
                return manager.listResources("fx", file -> file.equals(TRAILER)
                                || (file.getNamespace().equals(Spd.MOD_ID) && file.getPath().endsWith(".fx")))
                        .keySet().stream()
                        .map(file -> file.withPath(path -> path.substring("fx/".length(), path.length() - ".fx".length())))
                        .toList();
            }

            @Override
            protected void apply(List<ResourceLocation> effects, ResourceManager manager, ProfilerFiller profiler) {
                FXHelper.keepPreloaded(effects);
            }
        });
    }
}
