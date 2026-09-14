package com.example.spd.effect;

import com.example.spd.entity.ai.SpdPrey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * 仇恨：被「怨恨」缠身的攻击者打中时挂上的增益标记，持续 {@value #DURATION_TICKS} tick。
 *
 * <p><b>拿到它就会变成失控的攻击者</b>：主动扑向半径内最近的其他生物，<b>无视原版的敌对关系</b>
 * ——包括平时绝不会互殴的同类（一只中了仇恨的铁傀儡会去打别的铁傀儡）。这正是原版
 * {@code NearestAttackableTargetGoal} 做不到的：它经过的 {@code TargetingConditions} 会把
 * “同类 / 盟友”过滤掉。</p>
 *
 * <p>实现方式刻意放在效果自己的 {@code applyEffectTick} 里而不是给它加目标 AI：仇恨可以挂在
 * <b>任何</b>生物身上（铁傀儡、牛、僵尸、别的模组的怪……），而在原版类上加目标是做不到的；
 * 而 {@code MobEffect} 的 tick 回调对每个生物都生效。选中目标后直接 {@code Mob#setTarget}，
 * 该生物原有的近战行为目标（铁傀儡的 {@code MeleeAttackGoal}、僵尸的 {@code ZombieAttackGoal} 等）
 * 本来就只读 {@code getTarget()}，于是自然就追上去打了。</p>
 *
 * <p>两点分寸：只挑“比当前目标更近”的猎物，因此不会把已经贴身的目标换掉、也不会来回抖动；
 * 依然不把 {@code spd} 自己的生物当目标，保持“模组生物之间不互殴”的既有约定。</p>
 */
public final class HatredEffect extends MobEffect {

    public static final int DURATION_TICKS = 30 * 20;

    /** 重新选目标的间隔（tick）。真正查实体平均每 20 tick 一次。 */
    private static final int RETARGET_INTERVAL_TICKS = 20;

    /** 搜索横向距离上限（格）：{@code FOLLOW_RANGE} 可能是 35，直接全量扫描太贵。 */
    private static final double MAX_SEARCH_RANGE = 16.0D;

    /** 搜索盒垂直半径（格）：地面生物不需要把查询盒垂直膨胀到 FOLLOW_RANGE 那么大。 */
    private static final double SEARCH_VERTICAL_RANGE = 8.0D;

    /** 当前目标已经在近战距离内时不再重新索敌（避免为“更近的猎物”白跑整圈实体查询）。 */
    private static final double ENGAGED_DISTANCE_SQR = 16.0D;

    public HatredEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x9B3427);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % RETARGET_INTERVAL_TICKS == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        // 只有 Mob 有 setTarget 可言；玩家拿到这个效果不做任何事。
        if (!(entity instanceof Mob mob) || mob.level().isClientSide) {
            return true;
        }
        LivingEntity current = mob.getTarget();
        // 已经贴脸时没必要为了“找更近的”再扫一圈：保持当前目标，省下一次实体查询。
        if (current != null && current.isAlive() && mob.distanceToSqr(current) <= ENGAGED_DISTANCE_SQR) {
            return true;
        }
        LivingEntity victim = findNearestVictim(mob);
        if (victim == null) {
            return true;
        }
        // 只在「没有目标 / 目标已死 / 当前目标还没贴身」时按更近者换目标：方便收掉远处的猎物，
        // 又不会在已经接战时抖动。
        if (current == null
                || !current.isAlive()
                || mob.distanceToSqr(victim) < mob.distanceToSqr(current)) {
            mob.setTarget(victim);
        }
        return true;
    }

    @Nullable
    private static LivingEntity findNearestVictim(Mob mob) {
        double range = Math.min(mob.getAttributeValue(Attributes.FOLLOW_RANGE), MAX_SEARCH_RANGE);
        AABB searchArea = mob.getBoundingBox().inflate(range, SEARCH_VERTICAL_RANGE, range);
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : mob.level().getEntitiesOfClass(LivingEntity.class, searchArea)) {
            if (candidate == mob
                    || !candidate.isAlive()
                    || (candidate instanceof Player player && player.isSpectator())
                    || SpdPrey.isSpdEntity(candidate)) {
                continue;
            }
            double distance = mob.distanceToSqr(candidate);
            if (distance <= range * range && distance < nearestDistance) {
                nearestDistance = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }
}
