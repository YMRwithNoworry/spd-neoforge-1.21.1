package com.example.spd.infection;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Four-by-four chunk cell used by the sparse, loaded-world infection ledger. */
public record InfectionRegionKey(String dimension, int x, int z) {
    public static InfectionRegionKey at(ServerLevel level, BlockPos pos) {
        return new InfectionRegionKey(level.dimension().location().toString(),
                Math.floorDiv(pos.getX() >> 4, 4), Math.floorDiv(pos.getZ() >> 4, 4));
    }

    public String encode() { return dimension + "|" + x + "|" + z; }

    public static InfectionRegionKey decode(String value) {
        String[] parts = value.split("\\|", 3);
        if (parts.length != 3) return null;
        if (parts[0].indexOf(':') < 1) return null;
        try { return new InfectionRegionKey(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2])); }
        catch (NumberFormatException ignored) { return null; }
    }
}
