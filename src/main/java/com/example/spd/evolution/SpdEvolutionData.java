package com.example.spd.evolution;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** All dimensions in one save contribute to the overworld's pain total. */
final class SpdEvolutionData extends SavedData {
    private static final String NAME = "spd_evolution";
    private static final String PAIN = "Pain";
    private static final Factory<SpdEvolutionData> FACTORY =
            new Factory<>(SpdEvolutionData::new, SpdEvolutionData::load);

    private double pain;
    private SpdEvolutionStage stage = SpdEvolutionStage.DORMANT;
    private boolean stageChanged;

    static SpdEvolutionData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    private static SpdEvolutionData load(CompoundTag tag, HolderLookup.Provider registries) {
        SpdEvolutionData data = new SpdEvolutionData();
        double saved = tag.getDouble(PAIN);
        data.pain = Double.isFinite(saved) ? Math.max(0, saved) : 0;
        data.stage = SpdEvolutionStage.at(data.pain);
        return data;
    }

    void record(double damage) {
        pain += damage;
        setDirty();
        SpdEvolutionStage next = SpdEvolutionStage.at(pain);
        if (next != stage) {
            stage = next;
            stageChanged = true;
        }
    }

    boolean takeStageChange() {
        boolean changed = stageChanged;
        stageChanged = false;
        return changed;
    }

    double pain() {
        return pain;
    }

    SpdEvolutionStage stage() {
        return stage;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putDouble(PAIN, pain);
        return tag;
    }
}
