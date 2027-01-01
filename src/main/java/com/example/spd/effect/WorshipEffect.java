package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Mob;

/** Restore AI for mobs saved while frozen by the retired weather effect. */
public final class WorshipEffect extends MobEffect {
    public WorshipEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x8F3340);
    }

    @Override
    public boolean applyEffectTick(net.minecraft.world.entity.LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide && entity instanceof Mob mob && mob.isNoAi()) {
            mob.setNoAi(false);
        }
        return false;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }
}
