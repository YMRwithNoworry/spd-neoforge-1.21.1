package com.example.spd.difficulty;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;

/** Registers the in-game SPD difficulty rule and reacts to its server-side changes. */
public final class SpdDifficultyGameRules {
    public static final GameRules.Key<GameRules.IntegerValue> SPD_DIFFICULTY = GameRules.register(
            "spdDifficulty",
            GameRules.Category.MISC,
            GameRules.IntegerValue.create(
                    SpdDifficulty.defaultDifficulty().gameRuleValue(), SpdDifficultyGameRules::onChanged));

    private SpdDifficultyGameRules() {
    }

    /** Forces this class to initialize before Minecraft constructs a world's game-rule set. */
    public static void register() {
    }

    private static void onChanged(MinecraftServer server, GameRules.IntegerValue value) {
        SpdDifficulty difficulty = SpdDifficulty.byGameRuleValue(value.get());
        if (difficulty == null) {
            SpdDifficulty fallback = SpdDifficulty.defaultDifficulty();
            if (value.get() != fallback.gameRuleValue()) {
                value.set(fallback.gameRuleValue(), server);
            }
            return;
        }
        if (server == null) {
            return;
        }
        SpdDifficultyState.updateCurrent(difficulty);
        SpdDifficultyEvents.rescaleLoadedMobs(server);
    }
}
