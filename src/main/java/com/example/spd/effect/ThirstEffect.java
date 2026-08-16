package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public final class ThirstEffect extends MobEffect {
    public static final int DURATION_TICKS = 30 * 20;

    public ThirstEffect() {
        super(MobEffectCategory.HARMFUL, 0xA56A32);
    }
}
