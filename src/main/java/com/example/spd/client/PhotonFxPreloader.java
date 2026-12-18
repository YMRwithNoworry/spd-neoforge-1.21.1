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
    private static final List<ResourceLocation> OPTIONAL_EFFECTS = List.of(
            ResourceLocation.fromNamespaceAndPath("trailer", "trailer"),
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bloodthirst_sickle_trail"));

    private PhotonFxPreloader() {}

    @SubscribeEvent
    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new SimplePreparableReloadListener<Void>() {
            @Override
            protected Void prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
                return null;
            }

            @Override
            protected void apply(Void prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
                resourceManager.listResources("fx", location -> location.getNamespace().equals(Spd.MOD_ID)
                                && location.getPath().startsWith("fx/") && location.getPath().endsWith(".fx"))
                        .keySet().forEach(PhotonFxPreloader::preloadResource);
                OPTIONAL_EFFECTS.stream()
                        .filter(id -> resourceManager.getResource(toFileLocation(id)).isPresent())
                        .forEach(PhotonFxPreloader::preload);
            }
        });
    }

    private static void preload(ResourceLocation id) {
        FXHelper.getFX(id);
    }

    private static void preloadResource(ResourceLocation file) {
        String path = file.getPath();
        String effectPath = path.substring("fx/".length(), path.length() - ".fx".length());
        preload(ResourceLocation.fromNamespaceAndPath(file.getNamespace(), effectPath));
    }

    private static ResourceLocation toFileLocation(ResourceLocation id) {
        return ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "fx/" + id.getPath() + ".fx");
    }
}
