package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import terrablender.api.Region;
import terrablender.api.RegionType;

import java.util.function.Consumer;

/** 独立的内陆盐晶区可与原有冷热气候带中的盐晶之地相连。 */
public final class SaltCrystalRegion extends Region {
    public SaltCrystalRegion() {
        super(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "salt_crystal"), RegionType.OVERWORLD, 2);
    }

    @Override
    public void addBiomes(Registry<Biome> biomeRegistry,
            Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
        // 仅按大陆度划分，避免山脊、谷地或温湿度变化切碎盐晶区。海岸和海洋交回原版。
        Climate.Parameter full = Climate.Parameter.span(-1.0F, 1.0F);
        addBiome(mapper, full, full, Climate.Parameter.span(-0.11F, 1.0F), full, full, full,
                0.0F, SpdBiomes.SALT_CRYSTAL_LAND);
        addBiome(mapper, full, full, Climate.Parameter.span(-1.2F, -0.11F), full, full, full,
                0.0F, DEFERRED_PLACEHOLDER);
    }
}
