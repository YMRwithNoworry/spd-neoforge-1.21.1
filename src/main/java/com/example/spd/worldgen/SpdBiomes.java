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
    public static final ResourceKey<Biome> GRUDGE_CINDER_WASTE = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "grudge_cinder_waste"));
    public static final ResourceKey<Biome> BLOODMARROW_MIRE = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bloodmarrow_mire"));
    public static final ResourceKey<Biome> INVERSE_GRUDGE_RIFT = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "inverse_grudge_rift"));
    public static final ResourceKey<Biome> SALT_CRYSTAL_LAND = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "salt_crystal_land"));

    public static final ResourceKey<Biome> CYST_HIGHLANDS = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "cyst_highlands"));

    private SpdBiomes() {
    }
}
