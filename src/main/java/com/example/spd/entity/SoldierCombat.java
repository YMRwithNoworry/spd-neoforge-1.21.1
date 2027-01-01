package com.example.spd.entity;

import com.example.spd.Spd;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SoldierCombat {
    private static final String SLOWED = "spd.shield_slow";

    private SoldierCombat() {}

    private static boolean guarding(Mob mob, LivingEntity target) {
        return target instanceof SoldierEntity soldier && soldier.isShieldBearer() && soldier.isAlive()
                && soldier.getTarget() == mob && soldier.inRange(mob, 10) && soldier.hasLineOfSight(mob);
    }

    static void challenge(SoldierEntity guard, LivingEntity enemy) {
        if (!(enemy instanceof Mob mob) || !guarding(mob, guard)) return;
        if (mob.getTarget() != guard) {
            if (guarding(mob, mob.getTarget())) return;
            mob.setTarget(guard);
        } else if (guard.tickCount % 10 != 0) return;
        // 使用 Brain 的生物从攻击记忆中取目标。未注册此记忆的普通生物会忽略写入。
        mob.getBrain().setMemoryWithExpiry(MemoryModuleType.ATTACK_TARGET, guard, 20);
    }

    @SubscribeEvent
    public static void keepFocus(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && guarding(mob, mob.getTarget())) {
            event.setNewAboutToBeSetTarget(mob.getTarget());
        }
    }

    // 标记本次附加的无限缓慢，离开战斗或重载后只清除自己的效果。
    @SubscribeEvent
    public static void updateSlow(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) return;
        if (mob.getTarget() instanceof SoldierEntity soldier && soldier.isShieldBearer()
                && soldier.isAlive() && soldier.inRange(mob, 32)) {
            if (!mob.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                    && mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, -1, 0), soldier)) {
                mob.addTag(SLOWED);
            }
        } else if (mob.getTags().contains(SLOWED)) {
            MobEffectInstance slow = mob.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if (slow != null && slow.isInfiniteDuration() && slow.getAmplifier() == 0) {
                mob.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            }
            mob.removeTag(SLOWED);
        }
    }

    @SubscribeEvent
    public static void passThroughAllies(ProjectileImpactEvent event) {
        if (SoldierEntity.isBolt(event.getProjectile()) && event.getRayTraceResult() instanceof EntityHitResult hit
                && hit.getEntity() instanceof SoldierEntity) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void damage(LivingIncomingDamageEvent event) {
        // 原版箭伤随飞行速度变化，这里只固定减免前的伤害。
        if (event.getSource().getDirectEntity() instanceof SoldierBolt arrow && arrow.getType() == Spd.SALT_ARROW.get()) {
            event.setAmount(arrow.damage());
            return;
        }
        if (SoldierEntity.isBolt(event.getSource().getDirectEntity())) {
            if (event.getEntity() instanceof SoldierEntity) event.setCanceled(true);
            else event.setAmount(event.getSource().getDirectEntity() instanceof SoldierBolt bolt ? bolt.damage() : 5F);
            return;
        }
        if (event.getEntity() instanceof SoldierEntity soldier && soldier.isShieldBearer()
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !soldier.level().getEntitiesOfClass(Mob.class, soldier.getBoundingBox().inflate(32 * soldier.combatScale()),
                        m -> m.isAlive() && m.getTarget() == soldier).isEmpty()) {
            event.setAmount(event.getAmount() * (float) (1 - .4 * soldier.combatScale()));
        }
    }
}
