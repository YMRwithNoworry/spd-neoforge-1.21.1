package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 心智侵蚀：怨骸末影「处决闪现」命中后施加的负面效果。
 *
 * <p>它本身不掉血，表现是“被夺走行动力”：屏幕扭曲（客户端后处理）＋在持续期间无法使用物品，
 * 后者由 {@code ThirstGameplayEvents} 里的物品使用拦截统一处理。</p>
 */
public final class MindErosionEffect extends MobEffect {

    /** 处决命中的持续时间（3 秒）。 */
    public static final int DURATION_TICKS = 3 * 20;

    public MindErosionEffect() {
        super(MobEffectCategory.HARMFUL, 0x5B1E6E);
    }
}
