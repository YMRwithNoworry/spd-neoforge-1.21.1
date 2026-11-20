package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Mob;

/** 血雨期间 SPD 生物的膜拜状态；天气系统负责延长它并冻结 AI。 */
public final class WorshipEffect extends MobEffect {
    public WorshipEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x8F3340);
    }

    @Override
    public boolean applyEffectTick(net.minecraft.world.entity.LivingEntity entity, int amplifier) {
        if (entity instanceof Mob mob) {
            if (mob.getTarget() != null) {
                mob.setTarget(null);
            }
            if (!mob.getNavigation().isDone()) {
                mob.getNavigation().stop();
            }
            if (mob.getDeltaMovement().x != 0.0D || mob.getDeltaMovement().z != 0.0D) {
                mob.setDeltaMovement(0.0D, mob.getDeltaMovement().y, 0.0D);
            }
        }
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }
}
