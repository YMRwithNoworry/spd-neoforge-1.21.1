package com.example.spd.infection;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent server-authoritative campaign evidence and regional node counts. */
public final class WorldInfectionData extends SavedData {
    public static final String DATA_NAME = "spd_world_progression";
    private static final int SCHEMA = 2;
    private static final int MAX_REGIONS = 256;
    private static final int MAX_SURVEYED_REGIONS = 512;
    private static final int MAX_BIOME_SAMPLES = 16;
    private static final String TAG_SCHEMA = "Schema";
    private long evolutionPoints;
    private int stage = InfectionStage.SILENT_DEPOSIT.level();
    private final EnumSet<InfectionEvidence> evidence = EnumSet.noneOf(InfectionEvidence.class);
    private final Map<InfectionRegionKey, Integer> nodesByRegion = new HashMap<>();
    private final Set<String> surveyedRegions = new HashSet<>();
    private final Set<String> biomeSamples = new HashSet<>();

    public WorldInfectionData() {}

    public static WorldInfectionData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(WorldInfectionData::new, WorldInfectionData::load), DATA_NAME);
    }

    public static WorldInfectionData load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        WorldInfectionData data = new WorldInfectionData();
        data.evolutionPoints = Math.max(0L, tag.getLong("EvolutionPoints"));
        data.stage = Math.max(1, Math.min(6, tag.getInt("Stage")));
        ListTag evidenceTag = tag.getList("Evidence", Tag.TAG_STRING);
        for (int i = 0; i < evidenceTag.size(); i++) {
            try { data.evidence.add(InfectionEvidence.valueOf(evidenceTag.getString(i))); }
            catch (IllegalArgumentException ignored) { }
        }
        ListTag regionTag = tag.getList("Regions", Tag.TAG_COMPOUND);
        for (int i = 0; i < regionTag.size() && data.nodesByRegion.size() < MAX_REGIONS; i++) {
            CompoundTag item = regionTag.getCompound(i);
            InfectionRegionKey key = InfectionRegionKey.decode(item.getString("Key"));
            int nodes = item.getInt("Nodes");
            if (key != null && nodes > 0) data.nodesByRegion.put(key, nodes);
        }
        loadStringSet(tag, "Surveyed", data.surveyedRegions, MAX_SURVEYED_REGIONS);
        loadStringSet(tag, "Biomes", data.biomeSamples, MAX_BIOME_SAMPLES);
        if (tag.getInt(TAG_SCHEMA) < SCHEMA) data.setDirty();
        return data;
    }

    private static void loadStringSet(CompoundTag tag, String key, Set<String> target, int max) {
        ListTag values = tag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < values.size() && target.size() < max; i++) target.add(values.getString(i));
    }

    public long evolutionPoints() { return evolutionPoints; }

    void addEvolutionPoints(int amount) {
        evolutionPoints += amount;
        setDirty();
    }

    public InfectionStage stage() { return InfectionStage.byLevel(stage); }
    public boolean hasEvidence(InfectionEvidence item) { return evidence.contains(item); }
    public int activeNodeCount() { return nodesByRegion.values().stream().mapToInt(Integer::intValue).sum(); }
    public int surveyedSiteCount() { return surveyedRegions.size(); }
    public int observedBiomeCount() { return biomeSamples.size(); }

    public boolean survey(ServerLevel level, BlockPos pos, String biomeId) {
        InfectionRegionKey key = InfectionRegionKey.at(level, pos);
        boolean firstSurvey = surveyedRegions.add(key.encode());
        if (surveyedRegions.size() > MAX_SURVEYED_REGIONS) surveyedRegions.remove(key.encode());
        if (biomeId != null && !biomeId.isBlank() && biomeSamples.size() < MAX_BIOME_SAMPLES) biomeSamples.add(biomeId);
        setDirty();
        advance(level);
        return firstSurvey;
    }

    public void record(ServerLevel level, BlockPos pos, InfectionEvidence item) {
        if (evidence.add(item)) setDirty();
        advance(level);
    }

    public void recordFinaleOutcome(ServerLevel level, BlockPos pos, InfectionEvidence outcome) {
        if (stage == InfectionStage.INVERSE_CATASTROPHE.level()) record(level, pos, outcome);
    }

    public void nodePlaced(ServerLevel level, BlockPos pos) {
        InfectionRegionKey key = InfectionRegionKey.at(level, pos);
        if (nodesByRegion.containsKey(key) || nodesByRegion.size() < MAX_REGIONS) {
            nodesByRegion.merge(key, 1, Integer::sum);
        }
        evidence.add(InfectionEvidence.NODE_ACTIVATED);
        setDirty();
        advance(level);
    }

    public void nodeRemoved(ServerLevel level, BlockPos pos, boolean suppressed) {
        InfectionRegionKey key = InfectionRegionKey.at(level, pos);
        int nodes = nodesByRegion.getOrDefault(key, 0);
        if (nodes > 1) {
            nodesByRegion.put(key, nodes - 1);
        } else {
            nodesByRegion.remove(key);
        }
        if (suppressed) evidence.add(InfectionEvidence.NODE_SUPPRESSED);
        setDirty();
        advance(level);
    }

    public int nearbyNodeCount(ServerLevel level, BlockPos pos, int radiusRegions) {
        InfectionRegionKey origin = InfectionRegionKey.at(level, pos);
        int count = 0;
        for (Map.Entry<InfectionRegionKey, Integer> entry : nodesByRegion.entrySet()) {
            InfectionRegionKey candidate = entry.getKey();
            if (candidate.dimension().equals(origin.dimension())
                    && Math.abs(candidate.x() - origin.x()) <= radiusRegions
                    && Math.abs(candidate.z() - origin.z()) <= radiusRegions) count += entry.getValue();
        }
        return count;
    }

    public boolean startFinale(ServerLevel level) {
        if (stage < InfectionStage.BLACKTIDE_NEST.level() || !canAdvanceToFinale()) return false;
        evidence.add(InfectionEvidence.FINAL_STARTED);
        stage = InfectionStage.INVERSE_CATASTROPHE.level();
        setDirty();
        announce(level);
        return true;
    }

    public void recordFinalePreparation() {
        evidence.add(InfectionEvidence.CORE_ASSEMBLED);
        setDirty();
        advance(null);
    }

    private boolean canAdvanceToFinale() {
        return evidence.contains(InfectionEvidence.CORE_ASSEMBLED)
                && evidence.contains(InfectionEvidence.THREE_ANCHORS)
                && evidence.contains(InfectionEvidence.NODE_SUPPRESSED);
    }

    private void advance(ServerLevel level) {
        int previous = stage;
        boolean changed = false;
        while (stage < InfectionStage.BLACKTIDE_NEST.level() && meets(stage + 1)) {
            stage++;
            changed = true;
        }
        if (stage == InfectionStage.BLACKTIDE_NEST.level() && evidence.contains(InfectionEvidence.FINAL_STARTED)
                && canAdvanceToFinale()) {
            stage = InfectionStage.INVERSE_CATASTROPHE.level();
            changed = true;
        }
        if (changed) {
            setDirty();
            if (level != null) announce(level);
        }
        if (stage < previous) throw new IllegalStateException("World infection stages cannot regress");
    }

    private void announce(ServerLevel level) {
        String text = "世界感染阶段推进：" + stage().displayName().getString();
        level.getServer().getPlayerList().broadcastSystemMessage(
                net.minecraft.network.chat.Component.literal(text), false);
    }

    private boolean meets(int next) {
        return switch (next) {
            case 2 -> surveyedRegions.size() >= 2 && evidence.contains(InfectionEvidence.FIRST_CONVERSION);
            case 3 -> evidence.contains(InfectionEvidence.CONFLICT_WITNESSED)
                    && evidence.contains(InfectionEvidence.ECHO_SAMPLE);
            case 4 -> evidence.contains(InfectionEvidence.NODE_ACTIVATED)
                    && evidence.contains(InfectionEvidence.MIGRATION_TRACED) && activeNodeCount() >= 2;
            case 5 -> evidence.contains(InfectionEvidence.NODE_LINKED)
                    && evidence.contains(InfectionEvidence.THREE_ANCHORS)
                    && observedBiomeCount() >= 2;
            default -> false;
        };
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        tag.putInt(TAG_SCHEMA, SCHEMA);
        tag.putInt("Stage", stage);
        tag.putLong("EvolutionPoints", evolutionPoints);
        ListTag evidenceTag = new ListTag();
        for (InfectionEvidence item : evidence) evidenceTag.add(net.minecraft.nbt.StringTag.valueOf(item.name()));
        tag.put("Evidence", evidenceTag);
        ListTag regionTag = new ListTag();
        for (Map.Entry<InfectionRegionKey, Integer> entry : nodesByRegion.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putString("Key", entry.getKey().encode());
            item.putInt("Nodes", entry.getValue());
            regionTag.add(item);
        }
        tag.put("Regions", regionTag);
        tag.put("Surveyed", stringList(surveyedRegions));
        tag.put("Biomes", stringList(biomeSamples));
        return tag;
    }

    private static ListTag stringList(Set<String> values) {
        ListTag result = new ListTag();
        for (String value : values) result.add(net.minecraft.nbt.StringTag.valueOf(value));
        return result;
    }
}
