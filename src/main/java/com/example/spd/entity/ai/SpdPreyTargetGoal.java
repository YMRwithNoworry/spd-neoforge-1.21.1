package com.example.spd.entity.ai;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

/**
 * 「敌视一切非本模组生物」的共享目标 AI：把 {@link SpdPrey#isValidPrey} 接到原版的最近目标搜索上。
 *
 * <p>各生物只需要在自己的 {@code registerGoals()} 里 addGoal 一行即可，谓词统一放在 {@link SpdPrey}，
 * 避免每个生物各写一份。</p>
 *
 * <p>开销与原版目标选择一致：{@code randomInterval} 取原版默认的 10，平均每 10 tick 才做一次实体查询，
 * 命中之后由父类的 {@code canContinueToUse} 维持目标，因此不存在每 tick 的实体扫描。</p>
 *
 * <p>优先级的约定：加在各生物「玩家 / 村民 / 铁傀儡」等原有目标之后、漫游类目标之前，保证既有的
 * 玩家目标始终优先，同时不会插进任何既有目标之间改变原有次序。</p>
 */
public class SpdPreyTargetGoal extends NearestAttackableTargetGoal<Mob> {

    /** 搜索间隔（tick），与原版 {@code NearestAttackableTargetGoal} 的默认值一致。 */
    private static final int SEARCH_INTERVAL_TICKS = 10;

    public SpdPreyTargetGoal(Mob mob) {
        // mustSee = true：与原版敌对生物一致，只锁定视线内的猎物；
        // mustReach = false：不做寻路可达性预检，交给移动 AI 自己处理。
        super(mob, Mob.class, SEARCH_INTERVAL_TICKS, true, false, SpdPrey::isValidPrey);
    }
}
