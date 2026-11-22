package com.example.spd.effect;

import com.example.spd.Spd;
import com.example.spd.evolution.SpdEffectDamage;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/**
 * 怨念注入：怨骸爬噬者撕咬时注入的负面效果。
 *
 * <p>表现方式是模组既有的两套系统叠加，而不是新增一套理智数值：</p>
 * <ol>
 *   <li>每 {@link #DAMAGE_INTERVAL_TICKS} tick 造成一次魔法伤害（持续掉血）；</li>
 *   <li>同时把目标维持在 {@code spd:grudge}（怨恨）状态上 —— 怨恨会驱使附近生物主动攻击目标，
 *       这就是本模组用来表达“理智被侵蚀”的方式（PLAN 里没有独立的理智值系统）。</li>
 * </ol>
 */
public final class GrudgeInjectionEffect extends MobEffect {

    /** 撕咬一次注入的持续时间（10 秒）。 */
    public static final int DURATION_TICKS = 10 * 20;

    /** 掉血间隔：每 2 秒一次。 */
    public static final int DAMAGE_INTERVAL_TICKS = 40;

    /** 每次掉血的伤害量。 */
    private static final float DAMAGE_PER_TICK = 1.0F;

    /** 维持怨恨状态的时长（3 秒，每次掉血时刷新，因此注入期间怨恨不断）。 */
    private static final int GRUDGE_REFRESH_TICKS = 3 * 20;

    public GrudgeInjectionEffect() {
        super(MobEffectCategory.HARMFUL, 0x6B0F1A);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        int interval = DAMAGE_INTERVAL_TICKS >> amplifier;
        return interval > 0 && duration % interval == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) {
            return true;
        }
        entity.hurt(SpdEffectDamage.injection(entity, amplifier), DAMAGE_PER_TICK);
        entity.addEffect(new MobEffectInstance(Spd.GRUDGE, GRUDGE_REFRESH_TICKS, 0, false, false, false));
        return true;
    }
}
