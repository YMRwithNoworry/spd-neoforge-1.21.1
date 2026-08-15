package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Marker effect applied to a creature attacked by a grudge-inflicted attacker. */
public final class HatredEffect extends MobEffect {
    public static final int DURATION_TICKS = 30 * 20;

    public HatredEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x9B3427);
    }
}
