package com.example.spd.infection;

import net.minecraft.network.chat.Component;

/** 世界级感染阶段只向前推进，由调查、冲突与共鸣节点证据解锁。 */
public enum InfectionStage {
    SILENT_DEPOSIT(1, "静默沉积"),
    IRON_WHISPERS(2, "铁锈耳语"),
    GRUDGE_RESONANCE(3, "怨潮共振"),
    LIQUID_MIGRATION(4, "液态迁徙"),
    BLACKTIDE_NEST(5, "黑潮铸巢"),
    INVERSE_CATASTROPHE(6, "逆相灾变");

    private final int level;
    private final String displayName;

    InfectionStage(int level, String displayName) {
        this.level = level;
        this.displayName = displayName;
    }

    public int level() { return level; }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public Component displayName() { return Component.literal(displayName); }

    public static InfectionStage byLevel(int level) {
        for (InfectionStage stage : values()) if (stage.level == level) return stage;
        return SILENT_DEPOSIT;
    }
}
