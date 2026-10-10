package com.example.spd.infection;

import java.util.Comparator;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Bounded per-entity exposure and conflict memory stored in the entity's persistent NBT. */
public final class EntityInfectionState {
    public static final int MAX_EXPOSURE = 100;
    public static final int MEMORY_SLOTS = 4;
    public static final long MEMORY_TTL = 10L * 60L * 20L;
    private static final String KEY_EXPOSURE = "SpdInfectionExposure";
    private static final String KEY_EXPOSURE_TICK = "SpdInfectionExposureTick";
    private static final String KEY_MEMORIES = "SpdConflictMemories";

    private EntityInfectionState() {}

    public static int exposure(Entity entity) {
        return Math.max(0, Math.min(MAX_EXPOSURE, entity.getPersistentData().getInt(KEY_EXPOSURE)));
    }

    public static int stage(Entity entity) {
        int value = exposure(entity);
        return value >= 80 ? 5 : value >= 60 ? 4 : value >= 40 ? 3 : value >= 20 ? 2 : value > 0 ? 1 : 0;
    }

    public static int addExposure(Entity entity, int amount, long now) {
        if (amount <= 0 || entity.level().isClientSide) return exposure(entity);
        CompoundTag data = entity.getPersistentData();
        int value = Math.min(MAX_EXPOSURE, exposure(entity) + amount);
        data.putInt(KEY_EXPOSURE, value);
        data.putLong(KEY_EXPOSURE_TICK, now);
        return value;
    }

    public static int reduceExposure(Entity entity, int amount, long now) {
        CompoundTag data = entity.getPersistentData();
        int value = Math.max(0, exposure(entity) - Math.max(0, amount));
        data.putInt(KEY_EXPOSURE, value);
        data.putLong(KEY_EXPOSURE_TICK, now);
        return value;
    }

    /** Lazy decay avoids a global per-tick entity scan. One exposure point fades every 2 minutes. */
    public static int decay(LivingEntity entity, long now) {
        CompoundTag data = entity.getPersistentData();
        long previous = data.getLong(KEY_EXPOSURE_TICK);
        if (!data.contains(KEY_EXPOSURE_TICK) || now <= previous) return exposure(entity);
        int faded = (int) Math.min(MAX_EXPOSURE, (now - previous) / (2L * 60L * 20L));
        if (faded > 0) {
            data.putInt(KEY_EXPOSURE, Math.max(0, exposure(entity) - faded));
            data.putLong(KEY_EXPOSURE_TICK, previous + faded * (2L * 60L * 20L));
        }
        return exposure(entity);
    }

    public static void remember(LivingEntity victim, LivingEntity aggressor, long now, int intensity) {
        if (victim.level().isClientSide || aggressor == victim) return;
        CompoundTag data = victim.getPersistentData();
        ListTag memories = data.getList(KEY_MEMORIES, Tag.TAG_COMPOUND);
        UUID target = aggressor.getUUID();
        CompoundTag match = null;
        for (int i = 0; i < memories.size(); i++) {
            CompoundTag entry = memories.getCompound(i);
            if (entry.hasUUID("Target") && entry.getUUID("Target").equals(target)) { match = entry; break; }
        }
        if (match == null) {
            match = new CompoundTag();
            match.putUUID("Target", target);
            memories.add(match);
        }
        match.putLong("At", now);
        match.putInt("Weight", Math.min(100, match.getInt("Weight") + Math.max(1, intensity)));
        while (memories.size() > MEMORY_SLOTS) {
            int oldest = 0;
            for (int i = 1; i < memories.size(); i++) {
                if (memories.getCompound(i).getLong("At") < memories.getCompound(oldest).getLong("At")) oldest = i;
            }
            memories.remove(oldest);
        }
        data.put(KEY_MEMORIES, memories);
    }

    public static UUID strongestRecentTarget(LivingEntity entity, long now) {
        ListTag memories = entity.getPersistentData().getList(KEY_MEMORIES, Tag.TAG_COMPOUND);
        return java.util.stream.IntStream.range(0, memories.size()).mapToObj(memories::getCompound)
                .filter(entry -> now - entry.getLong("At") >= 0 && now - entry.getLong("At") <= MEMORY_TTL)
                .max(Comparator.comparingInt(entry -> entry.getInt("Weight")))
                .filter(entry -> entry.hasUUID("Target"))
                .map(entry -> entry.getUUID("Target")).orElse(null);
    }
}
