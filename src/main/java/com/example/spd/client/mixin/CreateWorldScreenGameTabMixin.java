package com.example.spd.client.mixin;

import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultyGameRules;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$GameTab")
public abstract class CreateWorldScreenGameTabMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void spd$addDifficultyOption(CreateWorldScreen screen, CallbackInfo callbackInfo,
                                         @Local GridLayout.RowHelper rows) {
        WorldCreationUiState state = screen.getUiState();
        CycleButton<SpdDifficulty> button = CycleButton.<SpdDifficulty>builder(difficulty ->
                        Component.translatable("spd.difficulty." + difficulty.id()))
                .withValues(SpdDifficulty.values())
                .withInitialValue(spd$selectedDifficulty(state))
                .withTooltip(difficulty -> Tooltip.create(spd$describeDifficulty(difficulty)))
                .create(0, 0, 210, 20, Component.translatable("spd.difficulty.option"), (cycleButton, difficulty) -> {
                    state.getGameRules().getRule(SpdDifficultyGameRules.SPD_DIFFICULTY)
                            .set(difficulty.gameRuleValue(), null);
                    state.onChanged();
                });

        rows.addChild(button, rows.newCellSettings().alignHorizontallyCenter());
        state.addListener(updatedState -> {
            SpdDifficulty selected = spd$selectedDifficulty(updatedState);
            if (selected != button.getValue()) {
                button.setValue(selected);
            }
            button.active = !updatedState.isDebug();
        });
    }

    @Unique
    private static SpdDifficulty spd$selectedDifficulty(WorldCreationUiState state) {
        SpdDifficulty selected = SpdDifficulty.byGameRuleValue(
                state.getGameRules().getInt(SpdDifficultyGameRules.SPD_DIFFICULTY));
        return selected != null ? selected : SpdDifficulty.defaultDifficulty();
    }

    @Unique
    private static Component spd$describeDifficulty(SpdDifficulty difficulty) {
        Component conversion = difficulty.conversionEnabled()
                ? Component.translatable("spd.difficulty.info.conversion", difficulty.nearbyConversionCap())
                : Component.translatable("spd.difficulty.info.conversion.disabled");

        return Component.translatable(
                        "spd.difficulty.info.stats",
                        spd$trim(difficulty.mobHealthMultiplier()),
                        spd$trim(difficulty.mobDamageMultiplier()),
                        spd$trim(difficulty.spawnRateMultiplier()))
                .append(Component.literal("\n"))
                .append(conversion)
                .append(Component.literal("\n"))
                .append(Component.translatable(
                        "spd.difficulty.info.crawler",
                        Math.round(difficulty.crawlerFusionChance() * 100.0F) + "%",
                        difficulty.crawlerFusionsToEvolve()))
                .append(Component.literal("\n"))
                .append(Component.translatable(
                        "spd.difficulty.info.gaze",
                        spd$trim(difficulty.gazeExecuteTicks() / 20.0D),
                        spd$trim(difficulty.gazeErosionStartTicks() / 20.0D),
                        spd$trim(difficulty.gazeErosionStepTicks() / 20.0D)));
    }

    @Unique
    private static String spd$trim(double value) {
        double rounded = Math.round(value * 100.0D) / 100.0D;
        return rounded == Math.rint(rounded) ? String.valueOf((long) rounded) : String.valueOf(rounded);
    }
}
