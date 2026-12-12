package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Erosion inflicted by SPD creatures, weakening attacks against SPD creatures. */
public final class ErosionEffect extends MobEffect {
    public static final int DURATION_TICKS = 5 * 60 * 20;
    public static final float SPD_DAMAGE_MULTIPLIER = 0.7F;

    public ErosionEffect() {
        super(MobEffectCategory.HARMFUL, 0x6B252B);
    }
}
