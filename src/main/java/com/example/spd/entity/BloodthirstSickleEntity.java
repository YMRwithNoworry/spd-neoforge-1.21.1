package com.example.spd.entity;

import com.example.spd.Spd;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server-authoritative boomerang flight, chained hits, and return behavior. */
public final class BloodthirstSickleEntity extends ThrowableItemProjectile {
    private static final double FLIGHT_SPEED = 2.6D;
    private static final double RETURN_SPEED = 3.8D;
    private static final double CHAIN_RADIUS = 5.0D;
    private static final double MAX_OUTBOUND_DISTANCE = 32.0D;
    private static final double RETURN_REACH = 0.8D;
    private static final int MAX_LIFETIME_TICKS = 20 * 12;
    private static final int BUFF_DURATION_TICKS = 5 * 20;

    private final Set<UUID> hitTargets = new HashSet<>();
    private Vec3 launchOrigin;
    private UUID nextTargetUuid;
    private int bounceCount;
    private boolean returning;

    public BloodthirstSickleEntity(EntityType<? extends BloodthirstSickleEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public BloodthirstSickleEntity(ServerLevel level, Player owner) {
        super(Spd.BLOODTHIRST_SICKLE_PROJECTILE.get(), owner, level);
        setItem(new ItemStack(Spd.BLOODTHIRST_SICKLE.get()));
        launchOrigin = owner.position();
        setNoGravity(true);
    }

    @Override
    protected Item getDefaultItem() {
        return Spd.BLOODTHIRST_SICKLE.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0D;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (level().isClientSide || returning || entity == getOwner() || !(entity instanceof LivingEntity living)) {
            return false;
        }
        return living.isAlive() && !hitTargets.contains(living.getUUID()) && super.canHitEntity(entity);
    }

    @Override
    public void tick() {
        setNoGravity(true);
        if (level().isClientSide) {
            super.tick();
            return;
        }
        if (!(level() instanceof ServerLevel serverLevel) || !(getOwner() instanceof Player owner)
                || !owner.isAlive() || owner.level() != level() || tickCount >= MAX_LIFETIME_TICKS) {
            discard();
            return;
        }

        if (returning) {
            steerToward(owner.getEyePosition(), RETURN_SPEED);
            if (distanceToSqr(owner.getEyePosition()) <= RETURN_REACH * RETURN_REACH) {
                discard();
                return;
            }
        } else if (nextTargetUuid != null) {
            Entity nextTarget = serverLevel.getEntity(nextTargetUuid);
            if (nextTarget instanceof LivingEntity living && living.isAlive()) {
                steerToward(living.getBoundingBox().getCenter(), FLIGHT_SPEED);
            } else {
                beginReturning(owner);
            }
        } else if (launchOrigin != null && position().distanceToSqr(launchOrigin)
                >= MAX_OUTBOUND_DISTANCE * MAX_OUTBOUND_DISTANCE) {
            beginReturning(owner);
        }

        super.tick();
        if (!isRemoved() && returning && distanceToSqr(owner.getEyePosition()) <= RETURN_REACH * RETURN_REACH) {
            discard();
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel serverLevel) || !(getOwner() instanceof Player owner)) {
            return;
        }
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target) {
            onLivingHit(serverLevel, owner, target);
        } else if (hit instanceof BlockHitResult) {
            if (returning) {
                discard();
            } else {
                beginReturning(owner);
            }
        }
    }

    private void onLivingHit(ServerLevel level, Player owner, LivingEntity target) {
        int extraBounceDamage = hitTargets.isEmpty() ? 0 : 3 * ++bounceCount;
        hitTargets.add(target.getUUID());

        double distance = owner.distanceTo(target);
        int distanceBonus = (int) Math.floor(Math.max(0.0D, 20.0D - distance));
        float damage = 12.0F + distanceBonus + extraBounceDamage;
        if (target.hurt(owner.damageSources().playerAttack(owner), damage)) {
            owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, BUFF_DURATION_TICKS, 0));
            owner.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, BUFF_DURATION_TICKS, 1));
        }

        LivingEntity nextTarget = findNextTarget(level, target.getBoundingBox().getCenter(), owner);
        if (nextTarget == null) {
            beginReturning(owner);
        } else {
            nextTargetUuid = nextTarget.getUUID();
            steerToward(nextTarget.getBoundingBox().getCenter(), FLIGHT_SPEED);
        }
    }

    private LivingEntity findNextTarget(ServerLevel level, Vec3 center, Player owner) {
        AABB searchArea = new AABB(
                center.x - CHAIN_RADIUS, center.y - CHAIN_RADIUS, center.z - CHAIN_RADIUS,
                center.x + CHAIN_RADIUS, center.y + CHAIN_RADIUS, center.z + CHAIN_RADIUS);
        LivingEntity closest = null;
        double closestDistance = CHAIN_RADIUS * CHAIN_RADIUS;

        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, searchArea)) {
            if (!(candidate instanceof Enemy) || candidate == owner || !candidate.isAlive()
                    || hitTargets.contains(candidate.getUUID()) || candidate.isAlliedTo(owner)) {
                continue;
            }
            double distance = candidate.position().distanceToSqr(center);
            if (distance <= closestDistance) {
                closest = candidate;
                closestDistance = distance;
            }
        }
        return closest;
    }

    private void beginReturning(Player owner) {
        returning = true;
        nextTargetUuid = null;
        steerToward(owner.getEyePosition(), RETURN_SPEED);
    }

    private void steerToward(Vec3 target, double speed) {
        Vec3 offset = target.subtract(position());
        double distance = offset.length();
        if (distance > 1.0E-3D) {
            // Keep the return step shorter than the remaining distance so it cannot overshoot the owner.
            setDeltaMovement(offset.scale(Math.min(speed, distance) / distance));
            hasImpulse = true;
        }
    }
}
