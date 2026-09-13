package com.example.spd.effect;

import com.example.spd.entity.ai.SpdPrey;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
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

    /** 重新选目标的间隔（tick）。每 tick 只做一次取模判断，真正查实体平均每 10 tick 一次。 */
    private static final int RETARGET_INTERVAL_TICKS = 10;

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
        LivingEntity victim = findNearestVictim(mob);
        if (victim == null) {
            return true;
        }
        LivingEntity current = mob.getTarget();
        // 只在「没有目标 / 目标已死」或「新猎物更近」时改目标：既不放过更近的猎物，也不会抖动。
        if (current == null || !current.isAlive() || mob.distanceToSqr(victim) < mob.distanceToSqr(current)) {
            mob.setTarget(victim);
        }
        return true;
    }

    @Nullable
    private static LivingEntity findNearestVictim(Mob mob) {
        double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        List<LivingEntity> candidates = mob.level()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        mob.getBoundingBox().inflate(range),
                        candidate -> candidate != mob
                                && candidate.isAlive()
                                && !(candidate instanceof Player player && player.isSpectator())
                                && !SpdPrey.isSpdEntity(candidate));
        return candidates.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }
}
