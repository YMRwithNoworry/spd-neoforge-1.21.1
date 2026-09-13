package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 怨念侵蚀：被怨骸末影凝视时累积的负面效果。
 *
 * <p>等级随凝视时间累加（由 {@code GrievewraithEntity} 的凝视 AI 施加），等级越高掉血越快；
 * 屏幕边缘的血红扭曲由客户端后处理链在玩家持有该效果时启用。</p>
 */
public final class GrudgeGazeEffect extends MobEffect {

    /** 效果刷新时长（tick）：凝视期间持续覆盖。 */
    public static final int REFRESH_TICKS = 3 * 20;

    /** 最高等级。 */
    public static final int MAX_AMPLIFIER = 4;

    private static final int TICK_INTERVAL = 20;

    public GrudgeGazeEffect() {
        super(MobEffectCategory.HARMFUL, 0x7A0E14);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % TICK_INTERVAL == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) {
            return true;
        }
        // 每秒掉 1 点，等级越高额外加成。
        entity.hurt(entity.damageSources().magic(), 1.0F + 0.5F * amplifier);
        return true;
    }
}
