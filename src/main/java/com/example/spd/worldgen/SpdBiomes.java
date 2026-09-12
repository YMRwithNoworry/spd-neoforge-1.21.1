package com.example.spd.worldgen;

import com.example.spd.Spd;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

public final class SpdBiomes {
    public static final ResourceKey<Biome> GRUDGE_GROVE = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "grudge_grove"));
    public static final ResourceKey<Biome> ABYSSAL_GRUDGE_SEA = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "abyssal_grudge_sea"));

    private SpdBiomes() {
    }
}
