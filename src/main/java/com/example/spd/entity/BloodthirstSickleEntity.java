package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.example.spd.entity.gaze.GazePart;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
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
    public static final int RETURN_TO_OFFHAND = -1;
    private static final double FLIGHT_SPEED = 2.6D;
    private static final double RETURN_SPEED = 3.8D;
    private static final double CHAIN_RADIUS = 5.0D;
    private static final double ENTITY_HITBOX_INFLATION = 0.3D;
    private static final double MAX_OUTBOUND_DISTANCE = 32.0D;
    private static final double RETURN_REACH = 0.8D;
    private static final int MAX_LIFETIME_TICKS = 20 * 12;
    private static final int BUFF_DURATION_TICKS = 5 * 20;
    private static final ResourceKey<DamageType> RETURN_DAMAGE = ResourceKey.create(
            Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "sickle_return"));

    private final Set<UUID> hitTargets = new HashSet<>();
    private Vec3 launchOrigin;
    private Entity chainTarget;
    private int bounceCount;
    private boolean returning;
    private Vec3 returnStart;
    private int returnSlot = -2;
    private boolean returnItemPending;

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

    public void prepareReturn(int slot) {
        returnSlot = slot;
        returnItemPending = true;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("SickleReturnSlot", returnSlot);
        tag.putBoolean("SickleReturnItemPending", returnItemPending);
        tag.putBoolean("SickleReturning", returning);
        if (launchOrigin != null) {
            tag.putDouble("SickleLaunchX", launchOrigin.x);
            tag.putDouble("SickleLaunchY", launchOrigin.y);
            tag.putDouble("SickleLaunchZ", launchOrigin.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        returnSlot = tag.getInt("SickleReturnSlot");
        returnItemPending = tag.getBoolean("SickleReturnItemPending");
        returning = tag.getBoolean("SickleReturning");
        if (tag.contains("SickleLaunchX") && tag.contains("SickleLaunchY") && tag.contains("SickleLaunchZ")) {
            launchOrigin = new Vec3(tag.getDouble("SickleLaunchX"), tag.getDouble("SickleLaunchY"),
                    tag.getDouble("SickleLaunchZ"));
        }
    }

    private static Entity victim(Entity entity) {
        return entity instanceof GazePart part ? part.getParent() : entity;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        // 回程单独扫描整段轨迹，避免原版投射物只处理最近的一个碰撞。
        return !level().isClientSide && !returning && isFreshTarget(entity);
    }

    private boolean isFreshTarget(Entity entity) {
        if (entity == getOwner() || entity instanceof ForgingGazeEntity
                || !(victim(entity) instanceof LivingEntity living)) return false;
        return living.isAlive() && !hitTargets.contains(living.getUUID()) && super.canHitEntity(entity);
    }

    @Override
    public void tick() {
        setNoGravity(true);
        if (level().isClientSide) {
            super.tick();
            return;
        }
        if (!(level() instanceof ServerLevel serverLevel)) {
            discard();
            return;
        }
        Player owner = getOwner() instanceof Player player ? player : null;
        if (owner == null || !owner.isAlive() || owner.level() != level() || tickCount >= MAX_LIFETIME_TICKS) {
            finishAndRecover(owner, serverLevel);
            return;
        }

        if (returning) {
            steerToward(owner.getEyePosition(), RETURN_SPEED);
        } else if (chainTarget != null) {
            // 部位没有单独注册到 UUID 索引，弹射期间直接跟踪目标部位。
            if (chainTarget.level() == serverLevel && canHitEntity(chainTarget)) {
                if (chainTarget.getBoundingBox().inflate(getBbWidth() * 0.5D).intersects(getBoundingBox())) {
                    hitTarget(serverLevel, owner, chainTarget);
                } else {
                    steerToward(chainTarget.getBoundingBox().getCenter(), FLIGHT_SPEED);
                }
            } else {
                beginReturning(owner);
            }
        } else if (launchOrigin != null && position().distanceToSqr(launchOrigin)
                >= MAX_OUTBOUND_DISTANCE * MAX_OUTBOUND_DISTANCE) {
            beginReturning(owner);
        }

        if (!returning && chainTarget == null) {
            Entity overlappingTarget = findOverlappingTarget(serverLevel);
            if (overlappingTarget != null) {
                hitTarget(serverLevel, owner, overlappingTarget);
            }
        }

        returnStart = position();
        super.tick();
        if (!isRemoved() && returning) {
            hitOnReturn(serverLevel, owner, returnStart, position());
            if (distanceToSqr(owner.getEyePosition()) <= RETURN_REACH * RETURN_REACH) {
                finishAndRecover(owner, serverLevel);
            }
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel serverLevel) || !(getOwner() instanceof Player owner)) {
            return;
        }
        if (hit instanceof EntityHitResult entityHit && canHitEntity(entityHit.getEntity())) {
            // 原版会在碰撞回调后立即按新速度移动，从实际接触点开始计算回程。
            setPos(hit.getLocation());
            hitTarget(serverLevel, owner, entityHit.getEntity());
        } else if (hit instanceof BlockHitResult) {
            if (returning) {
                hitOnReturn(serverLevel, owner, position(), hit.getLocation());
                finishAndRecover(owner, serverLevel);
            } else {
                beginReturning(owner);
            }
        }
    }

    private void hitTarget(ServerLevel level, Player owner, Entity target) {
        if (!hitTargets.isEmpty()) bounceCount++;
        hitTargets.add(victim(target).getUUID());
        DamageSource source = victim(target) instanceof Player
                ? level.damageSources().thrown(this, owner)
                : owner.damageSources().playerAttack(owner);
        damageTarget(owner, target, source, 1.0F);

        chainTarget = findNextTarget(level, target.getBoundingBox().getCenter(), owner);
        if (chainTarget == null) {
            beginReturning(owner);
        } else {
            steerToward(chainTarget.getBoundingBox().getCenter(), FLIGHT_SPEED);
        }
    }

    private void hitOnReturn(ServerLevel level, Player owner, Vec3 start, Vec3 end) {
        double radius = getBbWidth() * 0.5D + ENTITY_HITBOX_INFLATION;
        AABB path = new AABB(start, end).inflate(radius);
        for (Entity target : level.getEntities(this, path)) {
            Entity living = victim(target);
            if (!(living instanceof Enemy) || !isFreshTarget(target)
                    || living.isAlliedTo(owner) || owner.isAlliedTo(living)) continue;
            AABB bounds = target.getBoundingBox().inflate(radius);
            if (!bounds.contains(start) && bounds.clip(start, end).isEmpty()) continue;
            hitTargets.add(living.getUUID());
            damageTarget(owner, target, level.damageSources().source(RETURN_DAMAGE, this, owner), 0.5F);
        }
    }

    private void damageTarget(Player owner, Entity target, DamageSource source, float multiplier) {
        double distance = owner.distanceTo(target);
        int distanceBonus = (int) Math.floor(Math.max(0.0D, 20.0D - distance));
        float damage = (12.0F + distanceBonus + 3 * bounceCount) * multiplier;
        if (target.hurt(source, damage)) {
            owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, BUFF_DURATION_TICKS, 0));
            owner.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, BUFF_DURATION_TICKS, 1));
        }
    }

    private Entity findNextTarget(ServerLevel level, Vec3 center, Player owner) {
        AABB searchArea = new AABB(
                center.x - CHAIN_RADIUS, center.y - CHAIN_RADIUS, center.z - CHAIN_RADIUS,
                center.x + CHAIN_RADIUS, center.y + CHAIN_RADIUS, center.z + CHAIN_RADIUS);
        Entity closest = null;
        double closestDistance = CHAIN_RADIUS * CHAIN_RADIUS;

        for (Entity candidate : level.getEntities(this, searchArea)) {
            if (!(victim(candidate) instanceof Enemy) || !canHitEntity(candidate)
                    || victim(candidate).isAlliedTo(owner)) {
                continue;
            }
            double distance = candidate instanceof GazePart ? candidate.getBoundingBox().distanceToSqr(center)
                    : candidate.position().distanceToSqr(center);
            if (distance <= closestDistance) {
                closest = candidate;
                closestDistance = distance;
            }
        }
        return closest;
    }

    private Entity findOverlappingTarget(ServerLevel level) {
        AABB projectileBounds = getBoundingBox();
        AABB searchArea = projectileBounds.inflate(ENTITY_HITBOX_INFLATION);
        Entity closest = null;
        double closestDistance = Double.MAX_VALUE;

        for (Entity candidate : level.getEntities(this, searchArea)) {
            if (!canHitEntity(candidate)
                    || !candidate.getBoundingBox().inflate(ENTITY_HITBOX_INFLATION).intersects(projectileBounds)) {
                continue;
            }
            double distance = candidate.distanceToSqr(this);
            if (distance < closestDistance) {
                closest = candidate;
                closestDistance = distance;
            }
        }
        return closest;
    }

    private void beginReturning(Player owner) {
        returning = true;
        returnStart = position();
        hitTargets.clear();
        chainTarget = null;
        steerToward(owner.getEyePosition(), RETURN_SPEED);
    }

    private void steerToward(Vec3 target, double speed) {
        Vec3 offset = target.subtract(position());
        double distance = offset.length();
        if (distance > 1.0E-3D) {
            // Keep the return step shorter than the remaining distance so it cannot overshoot the owner.
            setDeltaMovement(offset.scale(Math.min(speed, distance) / distance));
            hasImpulse = true;
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
    }

    private void finishAndRecover(Player owner, ServerLevel serverLevel) {
        if (returnItemPending && !getItem().isEmpty()) {
            ItemStack returned = getItem().copy();
            boolean restoredToOriginalSlot = false;
            if (owner != null && owner.isAlive()) {
                if (returnSlot == RETURN_TO_OFFHAND && owner.getOffhandItem().isEmpty()) {
                    owner.setItemInHand(InteractionHand.OFF_HAND, returned);
                    restoredToOriginalSlot = true;
                } else if (returnSlot >= 0 && returnSlot < 9
                        && owner.getInventory().getItem(returnSlot).isEmpty()) {
                    owner.getInventory().setItem(returnSlot, returned);
                    restoredToOriginalSlot = true;
                }

                if (!restoredToOriginalSlot) {
                    owner.getInventory().add(returned);
                    if (!returned.isEmpty()) {
                        ServerLevel dropLevel = owner.level() instanceof ServerLevel playerLevel
                                ? playerLevel : serverLevel;
                        dropItem(dropLevel, owner.position(), returned);
                    }
                }
            } else {
                Vec3 dropPosition = owner == null ? position() : owner.position();
                ServerLevel dropLevel = owner != null && owner.level() instanceof ServerLevel playerLevel
                        ? playerLevel : serverLevel;
                dropItem(dropLevel, dropPosition, returned);
            }

            returnItemPending = false;
            setItem(ItemStack.EMPTY);
        }
        discard();
    }

    private static void dropItem(ServerLevel level, Vec3 position, ItemStack stack) {
        if (!stack.isEmpty()) {
            level.addFreshEntity(new ItemEntity(level, position.x, position.y + 0.4D, position.z, stack));
        }
    }
}
