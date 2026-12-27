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
        addBiome(
                mapper,
                ParameterUtils.Temperature.HOT,
                ParameterUtils.Humidity.DRY,
                ParameterUtils.Continentalness.MID_INLAND,
                ParameterUtils.Erosion.EROSION_2,
                ParameterUtils.Weirdness.MID_SLICE_NORMAL_ASCENDING,
                ParameterUtils.Depth.FULL_RANGE,
                0.32F,
                SpdBiomes.GRUDGE_CINDER_WASTE);
        addBiome(
                mapper,
                ParameterUtils.Temperature.WARM,
                ParameterUtils.Humidity.HUMID,
                ParameterUtils.Continentalness.NEAR_INLAND,
                ParameterUtils.Erosion.EROSION_3,
                ParameterUtils.Weirdness.MID_SLICE_NORMAL_ASCENDING,
                ParameterUtils.Depth.FULL_RANGE,
                0.3F,
                SpdBiomes.BLOODMARROW_MIRE);
        addBiome(
                mapper,
                ParameterUtils.Temperature.NEUTRAL,
                ParameterUtils.Humidity.ARID,
                ParameterUtils.Continentalness.FAR_INLAND,
                ParameterUtils.Erosion.EROSION_0,
                ParameterUtils.Weirdness.MID_SLICE_NORMAL_ASCENDING,
                ParameterUtils.Depth.FULL_RANGE,
                0.34F,
                SpdBiomes.INVERSE_GRUDGE_RIFT);
        // 让内陆低侵蚀区的峰顶和山谷连成一片，给山间平地留出空间。
        Climate.Parameter full = Climate.Parameter.span(-1.0F, 1.0F);
        addBiome(mapper, Climate.Parameter.span(-0.55F, 0.15F), Climate.Parameter.span(-0.4F, 0.2F),
                Climate.Parameter.span(0.03F, 1.0F), Climate.Parameter.span(-1.0F, -0.25F),
                full, full, 0.28F, SpdBiomes.CYST_HIGHLANDS);
        // 两个气候带分别贴近沙漠与冰原，让盐晶之地通常出现在这两类环境交界附近。
        addBiome(
                mapper,
                ParameterUtils.Temperature.HOT,
                ParameterUtils.Humidity.ARID,
                ParameterUtils.Continentalness.NEAR_INLAND,
                ParameterUtils.Erosion.EROSION_1,
                ParameterUtils.Weirdness.MID_SLICE_NORMAL_ASCENDING,
                ParameterUtils.Depth.FULL_RANGE,
                0.24F,
                SpdBiomes.SALT_CRYSTAL_LAND);
        addBiome(
                mapper,
                ParameterUtils.Temperature.FROZEN,
                ParameterUtils.Humidity.HUMID,
                ParameterUtils.Continentalness.MID_INLAND,
                ParameterUtils.Erosion.EROSION_1,
                ParameterUtils.Weirdness.MID_SLICE_NORMAL_ASCENDING,
                ParameterUtils.Depth.FULL_RANGE,
                0.24F,
                SpdBiomes.SALT_CRYSTAL_LAND);
    }
}
