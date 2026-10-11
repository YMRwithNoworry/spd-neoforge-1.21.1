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

/** Persistent server-authoritative global phase and sparse regional infection ledger. */
public final class WorldInfectionData extends SavedData {
    public static final String DATA_NAME = "spd_world_progression";
    private static final int SCHEMA = 1;
    private static final int MAX_REGIONS = 256;
    private static final int MAX_SURVEYED_REGIONS = 512;
    private static final int MAX_BIOME_SAMPLES = 16;
    private static final int ACTIVE_PRESSURE = 40;
    private static final String TAG_SCHEMA = "Schema";
    private int stage = InfectionStage.SILENT_DEPOSIT.level();
    private final EnumSet<InfectionEvidence> evidence = EnumSet.noneOf(InfectionEvidence.class);
    private final Map<String, RegionRecord> regions = new HashMap<>();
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
        data.stage = Math.max(1, Math.min(6, tag.getInt("Stage")));
        ListTag evidenceTag = tag.getList("Evidence", Tag.TAG_STRING);
        for (int i = 0; i < evidenceTag.size(); i++) {
            try { data.evidence.add(InfectionEvidence.valueOf(evidenceTag.getString(i))); }
            catch (IllegalArgumentException ignored) { }
        }
        ListTag regionTag = tag.getList("Regions", Tag.TAG_COMPOUND);
        for (int i = 0; i < regionTag.size() && data.regions.size() < MAX_REGIONS; i++) {
            CompoundTag item = regionTag.getCompound(i);
            InfectionRegionKey key = InfectionRegionKey.decode(item.getString("Key"));
            if (key != null) data.regions.put(key.encode(), new RegionRecord(
                    Math.max(0, Math.min(100, item.getInt("Pressure"))),
                    Math.max(0, item.getInt("Nodes")), Math.max(0L, item.getLong("LastActive"))));
        }
        loadStringSet(tag, "Surveyed", data.surveyedRegions, MAX_SURVEYED_REGIONS);
        loadStringSet(tag, "Biomes", data.biomeSamples, MAX_BIOME_SAMPLES);
        return data;
    }

    private static void loadStringSet(CompoundTag tag, String key, Set<String> target, int max) {
        ListTag values = tag.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < values.size() && target.size() < max; i++) target.add(values.getString(i));
    }

    public InfectionStage stage() { return InfectionStage.byLevel(stage); }
    public boolean hasEvidence(InfectionEvidence item) { return evidence.contains(item); }
    public int activeRegionCount() { return (int) regions.values().stream().filter(r -> r.pressure >= ACTIVE_PRESSURE).count(); }
    public int activeNodeCount() { return regions.values().stream().mapToInt(r -> r.nodes).sum(); }
    public int surveyedSiteCount() { return surveyedRegions.size(); }
    public int observedBiomeCount() { return biomeSamples.size(); }

    public int pressure(ServerLevel level, BlockPos pos) {
        RegionRecord record = regions.get(InfectionRegionKey.at(level, pos).encode());
        return record == null ? 0 : record.pressure;
    }

    public boolean isLocallyActive(ServerLevel level, BlockPos pos) {
        return pressure(level, pos) >= ACTIVE_PRESSURE;
    }

    public InfectionEcology ecology(ServerLevel level, BlockPos pos) {
        RegionRecord record = regions.get(InfectionRegionKey.at(level, pos).encode());
        return record == null ? InfectionEcology.TRACE : InfectionEcology.from(record.pressure, record.nodes);
    }

    public boolean survey(ServerLevel level, BlockPos pos, String biomeId) {
        InfectionRegionKey key = InfectionRegionKey.at(level, pos);
        boolean firstSurvey = surveyedRegions.add(key.encode());
        if (surveyedRegions.size() > MAX_SURVEYED_REGIONS) surveyedRegions.remove(key.encode());
        if (biomeId != null && !biomeId.isBlank() && biomeSamples.size() < MAX_BIOME_SAMPLES) biomeSamples.add(biomeId);
        RegionRecord region = region(key, level.getGameTime());
        region.lastActive = level.getGameTime();
        region.pressure = Math.min(100, region.pressure + 5);
        setDirty();
        advance(level);
        return firstSurvey;
    }

    public void record(ServerLevel level, BlockPos pos, InfectionEvidence item) {
        if (evidence.add(item)) setDirty();
        if (pos != null) {
            region(InfectionRegionKey.at(level, pos), level.getGameTime()).lastActive = level.getGameTime();
            setDirty();
        }
        advance(level);
    }

    public int changePressure(ServerLevel level, BlockPos pos, int delta) {
        InfectionRegionKey key = InfectionRegionKey.at(level, pos);
        RegionRecord region = region(key, level.getGameTime());
        int old = region.pressure;
        region.pressure = Math.max(0, Math.min(100, old + delta));
        region.lastActive = level.getGameTime();
        if (region.pressure == 0 && region.nodes == 0) regions.remove(key.encode());
        setDirty();
        if (delta > 0 && old < 70 && region.pressure >= 70) announceRegionalWarning(level, key, region);
        advance(level);
        return region.pressure;
    }

    /** Routes a bounded pressure charge through a player tool without exceeding regional caps. */
    public int routePressure(ServerLevel level, BlockPos pos, int delta) {
        int result = changePressure(level, pos, delta);
        if (delta > 0 && stage == InfectionStage.INVERSE_CATASTROPHE.level()) {
            record(level, pos, InfectionEvidence.FINAL_REDIRECTED);
        }
        return result;
    }

    public void recordFinaleOutcome(ServerLevel level, BlockPos pos, InfectionEvidence outcome) {
        if (stage == InfectionStage.INVERSE_CATASTROPHE.level()) record(level, pos, outcome);
    }

    private void announceRegionalWarning(ServerLevel level, InfectionRegionKey key, RegionRecord region) {
        String text = "感染预警：" + InfectionEcology.from(region.pressure, region.nodes).displayName()
                + "（区域压力 " + region.pressure + "%）";
        level.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class,
                        new net.minecraft.world.phys.AABB(
                                key.x() * 64, level.getMinBuildHeight(), key.z() * 64,
                                key.x() * 64 + 64, level.getMaxBuildHeight(), key.z() * 64 + 64))
                .forEach(player -> player.displayClientMessage(net.minecraft.network.chat.Component.literal(text), true));
        level.playSound(null, key.x() * 64 + 32, 80, key.z() * 64 + 32,
                net.minecraft.sounds.SoundEvents.SCULK_BLOCK_SPREAD,
                net.minecraft.sounds.SoundSource.HOSTILE, 0.65F, 0.7F);
    }

    public void nodePlaced(ServerLevel level, BlockPos pos) {
        RegionRecord region = region(InfectionRegionKey.at(level, pos), level.getGameTime());
        region.nodes++;
        region.pressure = Math.max(region.pressure, 40);
        region.lastActive = level.getGameTime();
        evidence.add(InfectionEvidence.NODE_ACTIVATED);
        setDirty();
        advance(level);
    }

    public void nodeRemoved(ServerLevel level, BlockPos pos, boolean suppressed) {
        InfectionRegionKey key = InfectionRegionKey.at(level, pos);
        RegionRecord region = regions.get(key.encode());
        if (region != null) {
            region.nodes = Math.max(0, region.nodes - 1);
            region.pressure = Math.max(0, region.pressure - (suppressed ? 25 : 10));
            region.lastActive = level.getGameTime();
            if (region.pressure == 0 && region.nodes == 0) regions.remove(key.encode());
        }
        if (suppressed) evidence.add(InfectionEvidence.NODE_SUPPRESSED);
        setDirty();
        advance(level);
    }

    public int nearbyNodeCount(ServerLevel level, BlockPos pos, int radiusRegions) {
        InfectionRegionKey origin = InfectionRegionKey.at(level, pos);
        int count = 0;
        for (Map.Entry<String, RegionRecord> entry : regions.entrySet()) {
            InfectionRegionKey candidate = InfectionRegionKey.decode(entry.getKey());
            if (candidate != null && candidate.dimension().equals(origin.dimension())
                    && Math.abs(candidate.x() - origin.x()) <= radiusRegions
                    && Math.abs(candidate.z() - origin.z()) <= radiusRegions) count += entry.getValue().nodes;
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

    public void decayQuietRegions(long now) {
        boolean changed = false;
        var iterator = regions.entrySet().iterator();
        while (iterator.hasNext()) {
            RegionRecord region = iterator.next().getValue();
            if (region.nodes == 0 && region.pressure > 0 && now - region.lastActive >= 6000L) {
                region.pressure = Math.max(0, region.pressure - 1);
                region.lastActive = now;
                changed = true;
                if (region.pressure == 0) iterator.remove();
            }
        }
        if (changed) setDirty();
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

    private RegionRecord region(InfectionRegionKey key, long now) {
        RegionRecord existing = regions.get(key.encode());
        if (existing != null) return existing;
        if (regions.size() >= MAX_REGIONS) {
            String removable = regions.entrySet().stream()
                    .filter(entry -> entry.getValue().nodes == 0)
                    .min(java.util.Comparator.comparingInt((Map.Entry<String, RegionRecord> e) -> e.getValue().pressure)
                            .thenComparingLong(e -> e.getValue().lastActive))
                    .map(Map.Entry::getKey).orElse(null);
            if (removable == null) return new RegionRecord(0, 0, now);
            regions.remove(removable);
        }
        RegionRecord created = new RegionRecord(0, 0, now);
        regions.put(key.encode(), created);
        return created;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        tag.putInt(TAG_SCHEMA, SCHEMA);
        tag.putInt("Stage", stage);
        ListTag evidenceTag = new ListTag();
        for (InfectionEvidence item : evidence) evidenceTag.add(net.minecraft.nbt.StringTag.valueOf(item.name()));
        tag.put("Evidence", evidenceTag);
        ListTag regionTag = new ListTag();
        for (Map.Entry<String, RegionRecord> entry : regions.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putString("Key", entry.getKey());
            item.putInt("Pressure", entry.getValue().pressure);
            item.putInt("Nodes", entry.getValue().nodes);
            item.putLong("LastActive", entry.getValue().lastActive);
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

    private static final class RegionRecord {
        private int pressure;
        private int nodes;
        private long lastActive;
        private RegionRecord(int pressure, int nodes, long lastActive) {
            this.pressure = pressure; this.nodes = nodes; this.lastActive = lastActive;
        }
    }
}
