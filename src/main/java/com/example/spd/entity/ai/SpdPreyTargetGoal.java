package com.example.spd.entity.ai;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;

/**
 * 「敌视一切非本模组生物」的共享目标 AI：把 {@link SpdPrey#isValidPrey} 接到原版的最近目标搜索上。
 *
 * <p>各生物只需要在自己的 {@code registerGoals()} 里 addGoal 一行即可，谓词统一放在 {@link SpdPrey}，
 * 避免每个生物各写一份。</p>
 *
 * <p>两个刻意的放宽（都是为了“模组外的一切都是猎物”这个目标，原版默认值反而会挡路）：</p>
 * <ul>
 *   <li><b>不用战斗条件</b>：父类构造器写死了 {@code TargetingConditions.forCombat()}，而战斗条件在
 *       {@code TargetingConditions#test} 里会额外要求 {@code mob.canAttack(候选)}、
 *       {@code mob.canAttackType(候选类型)} 和 {@code !mob.isAlliedTo(候选)}。这三条是原版为
 *       “同类不互殴 / 打不了恶魂”之类规则服务的，对“敌视模组外一切生物”全是多余的干扰，
 *       所以这里把 {@code targetConditions} 换成 {@code forNonCombat()} 版本——
 *       它仍然保留 <b>搜索半径、视线、以及我们的谓词</b>三重判定，只是不再施加那三条战斗限制。</li>
 *   <li><b>不要求视线（mustSee = false）</b>：墙后的猎物也会被锁定，符合“主动猎杀”而不是
 *       “看见了才追”。</li>
 * </ul>
 *
 * <p>开销：{@code randomInterval} 取原版默认的 10，平均每 10 tick 才做一次实体查询；命中之后由父类的
 * {@code canContinueToUse} 维持目标，不存在每 tick 的实体扫描。</p>
 */
public class SpdPreyTargetGoal extends NearestAttackableTargetGoal<Mob> {

    /** 搜索间隔（tick），与原版 {@code NearestAttackableTargetGoal} 的默认值一致。 */
    private static final int SEARCH_INTERVAL_TICKS = 10;

    public SpdPreyTargetGoal(Mob mob) {
        // mustSee = false：不要求视线；mustReach = false：不做寻路可达性预检，交给移动 AI 自己处理。
        super(mob, Mob.class, SEARCH_INTERVAL_TICKS, false, false, SpdPrey::isValidPrey);
        // 覆盖父类写死的 forCombat()，理由见类注释。
        this.targetConditions = TargetingConditions.forNonCombat()
                .range(this.getFollowDistance())
                .selector(SpdPrey::isValidPrey);
    }
}
