package com.example.spd.evolution;

import net.minecraft.network.chat.Component;

enum SpdEvolutionStage {
    DORMANT("dormant", 0, 0.0, 0.0, 0.0, 16.0),
    GROWTH("growth", 250, 0.15, 0.10, 0.0, 16.0),
    ADAPTATION("adaptation", 1_000, 0.25, 0.15, 0.0, 16.0),
    HUNT("hunt", 3_000, 0.35, 0.20, 0.50, 24.0),
    MIMICRY("mimicry", 7_500, 0.45, 0.25, 0.50, 24.0);

    private static final SpdEvolutionStage[] STAGES = values();
    private final String id;
    final int threshold;
    final double healthBonus;
    final double damageBonus;
    final double followBonus;
    final double preyRange;

    SpdEvolutionStage(String id, int threshold, double healthBonus, double damageBonus,
                      double followBonus, double preyRange) {
        this.id = id;
        this.threshold = threshold;
        this.healthBonus = healthBonus;
        this.damageBonus = damageBonus;
        this.followBonus = followBonus;
        this.preyRange = preyRange;
    }

    static SpdEvolutionStage at(double pain) {
        for (int i = STAGES.length - 1; i > 0; i--) {
            if (pain >= STAGES[i].threshold) {
                return STAGES[i];
            }
        }
        return DORMANT;
    }

    SpdEvolutionStage next() {
        return this == MIMICRY ? null : STAGES[ordinal() + 1];
    }

    boolean adapts() {
        return ordinal() >= ADAPTATION.ordinal();
    }

    Component displayName() {
        return Component.translatable("spd.evolution.stage." + id);
    }
}
