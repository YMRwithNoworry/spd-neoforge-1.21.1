package com.example.spd.worldgen;

import com.example.spd.Spd;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import terrablender.api.ParameterUtils;
import terrablender.api.Region;
import terrablender.api.RegionType;

import java.util.function.Consumer;

import com.mojang.datafixers.util.Pair;

public final class SpdOverworldRegion extends Region {
    public SpdOverworldRegion() {
        super(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "overworld"), RegionType.OVERWORLD, 2);
    }

    @Override
    public void addBiomes(
            Registry<Biome> biomeRegistry,
            Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
        addBiome(
                mapper,
                ParameterUtils.Temperature.COOL,
                ParameterUtils.Humidity.HUMID,
                ParameterUtils.Continentalness.MID_INLAND,
                ParameterUtils.Erosion.EROSION_1,
                ParameterUtils.Weirdness.MID_SLICE_NORMAL_ASCENDING,
                ParameterUtils.Depth.FULL_RANGE,
                0.35F,
                SpdBiomes.GRUDGE_GROVE);
        addBiome(
                mapper,
                ParameterUtils.Temperature.COOL,
                ParameterUtils.Humidity.HUMID,
                ParameterUtils.Continentalness.DEEP_OCEAN,
                ParameterUtils.Erosion.EROSION_1,
                ParameterUtils.Weirdness.MID_SLICE_NORMAL_ASCENDING,
                ParameterUtils.Depth.FULL_RANGE,
                0.3F,
                SpdBiomes.ABYSSAL_GRUDGE_SEA);
    }
}
