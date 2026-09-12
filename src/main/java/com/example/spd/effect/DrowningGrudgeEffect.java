package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 溺怨：在怨渊海水下停留过久后积累的减益。
 *
 * <p>效果本身不附带属性修饰器，等级越高只代表“溺怨”越重；真正的惩罚（幻觉、挖掘与攻击减速）由
 * {@link AbyssalGrudgeSeaEvents} 在 {@link #MAX_AMPLIFIER} 级时施加。</p>
 */
public final class DrowningGrudgeEffect extends MobEffect {

    /** 溺怨的最高等级（0 起算，即 溺怨 III）。 */
    public static final int MAX_AMPLIFIER = 2;
    /** 每一级溺怨所需的水下停留时间。 */
    public static final int TICKS_PER_STAGE = 15 * 20;

    public DrowningGrudgeEffect() {
        super(MobEffectCategory.HARMFUL, 0x1E3A34);
    }
}
