package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 净水：饮用“净水药水”后获得的短时保护，期间不再积累溺怨。
 */
public final class PurifiedEffect extends MobEffect {

    public static final int DURATION_TICKS = 90 * 20;

    public PurifiedEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x7FD8E8);
    }
}
