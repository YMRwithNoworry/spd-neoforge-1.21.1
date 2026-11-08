package com.example.spd.difficulty;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Current world difficulty, backed by the native {@code spdDifficulty} game rule.
 *
 * <p>The volatile cache keeps the existing tick-time consumers allocation-free. The former
 * {@code data/spd_difficulty.dat} value is imported once for worlds upgraded from older builds.</p>
 */
public final class SpdDifficultyState {
    private static final String LEGACY_DATA_NAME = "spd_difficulty";
    private static final String TAG_DIFFICULTY = "Difficulty";
    private static final String TAG_MIGRATED = "Migrated";

    private static volatile SpdDifficulty current = SpdDifficulty.defaultDifficulty();
    private static volatile boolean lastLoadHadData;

    private SpdDifficultyState() {
    }

    /** Current world difficulty; always non-null. */
    public static SpdDifficulty current() {
        return current;
    }

    /** Whether the most recently loaded world had the former saved-data difficulty file. */
    public static boolean hadDataOnLoad() {
        return lastLoadHadData;
    }

    /** Loads the game's rule, imports an unmigrated legacy value once, and refreshes the cache. */
    public static boolean loadFrom(ServerLevel level) {
        LegacyDifficultyData legacy = level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(LegacyDifficultyData::new, LegacyDifficultyData::load), LEGACY_DATA_NAME);
        GameRules.IntegerValue rule = level.getGameRules().getRule(SpdDifficultyGameRules.SPD_DIFFICULTY);
        SpdDifficulty selected = SpdDifficulty.byGameRuleValue(rule.get());
        if (selected == null) {
            selected = SpdDifficulty.defaultDifficulty();
            rule.set(selected.gameRuleValue(), level.getServer());
        }

        if (legacy.needsMigration()) {
            // An older world has no saved copy of this rule; its default value signals migration.
            if (selected == SpdDifficulty.defaultDifficulty()) {
                selected = legacy.difficulty();
                rule.set(selected.gameRuleValue(), level.getServer());
            }
            legacy.markMigrated();
        }

        current = selected;
        lastLoadHadData = legacy.persisted();
        return lastLoadHadData;
    }

    /** Changes the native game rule and returns whether its value changed. */
    public static boolean set(ServerLevel level, SpdDifficulty difficulty) {
        GameRules.IntegerValue rule = level.getGameRules().getRule(SpdDifficultyGameRules.SPD_DIFFICULTY);
        boolean changed = rule.get() != difficulty.gameRuleValue();
        rule.set(difficulty.gameRuleValue(), level.getServer());
        current = difficulty;
        return changed;
    }

    static void updateCurrent(SpdDifficulty difficulty) {
        current = difficulty;
    }

    /** Read-only compatibility data used solely for one-time migration from the former format. */
    private static final class LegacyDifficultyData extends SavedData {
        private SpdDifficulty difficulty = SpdDifficulty.defaultDifficulty();
        private boolean persisted;
        private boolean migrated;

        private static LegacyDifficultyData load(CompoundTag tag, HolderLookup.Provider registries) {
            LegacyDifficultyData data = new LegacyDifficultyData();
            SpdDifficulty parsed = SpdDifficulty.byId(tag.getString(TAG_DIFFICULTY));
            data.difficulty = parsed != null ? parsed : SpdDifficulty.defaultDifficulty();
            data.persisted = true;
            data.migrated = tag.getBoolean(TAG_MIGRATED);
            return data;
        }

        private SpdDifficulty difficulty() {
            return this.difficulty;
        }

        private boolean persisted() {
            return this.persisted;
        }

        private boolean needsMigration() {
            return this.persisted && !this.migrated;
        }

        private void markMigrated() {
            this.migrated = true;
            this.setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putString(TAG_DIFFICULTY, this.difficulty.id());
            tag.putBoolean(TAG_MIGRATED, this.migrated);
            return tag;
        }
    }
}
