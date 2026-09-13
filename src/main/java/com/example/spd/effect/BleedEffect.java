package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 流血：怨骸末影「镰刃横斩」造成的持续伤害。
 *
 * <p>3 秒内每秒 1 点；怨骸末影自身免疫该效果（见 {@code GrievewraithEntity#canBeAffected}）。</p>
 */
public final class BleedEffect extends MobEffect {

    /** 横斩施加的持续时间（3 秒）。 */
    public static final int DURATION_TICKS = 3 * 20;

    public BleedEffect() {
        super(MobEffectCategory.HARMFUL, 0x8E1F17);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) {
            return true;
        }
        entity.hurt(entity.damageSources().magic(), 1.0F);
        return true;
    }
}
