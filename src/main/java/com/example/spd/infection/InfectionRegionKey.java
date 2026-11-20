package com.example.spd.infection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Four-by-four chunk cell used by the sparse, loaded-world infection ledger. */
public record InfectionRegionKey(ResourceKey<Level> dimension, int x, int z) {
    public static InfectionRegionKey at(ServerLevel level, BlockPos pos) {
        return new InfectionRegionKey(level.dimension(),
                Math.floorDiv(pos.getX() >> 4, 4), Math.floorDiv(pos.getZ() >> 4, 4));
    }

    public String encode() { return dimension.location() + "|" + x + "|" + z; }

    public static InfectionRegionKey decode(String value) {
        String[] parts = value.split("\\|", 3);
        if (parts.length != 3 || parts[0].indexOf(':') < 1) return null;
        try {
            ResourceLocation location = ResourceLocation.tryParse(parts[0]);
            if (location == null) return null;
            return new InfectionRegionKey(
                    ResourceKey.create(Registries.DIMENSION, location),
                    Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
