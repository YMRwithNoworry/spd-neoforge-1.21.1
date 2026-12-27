package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.example.spd.entity.gaze.GazePart;
import com.example.spd.item.DawnOrbItem;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A temporary gravity well left by Newborn or a thrown spear. */
public final class NewbornBlackHoleEntity extends Entity {
    private static final int LIFETIME_TICKS = 15 * 20;
    private static final double PULL_RADIUS = 16.0D;
    private static final double CORE_RADIUS = 1.5D;
    private static final int SPEAR_EFFECT_TICKS = 5 * 20;
    private static final int SPEAR_COLLAPSE_TICKS = 20;
    private static final int SPEAR_LIFETIME_TICKS = SPEAR_EFFECT_TICKS + SPEAR_COLLAPSE_TICKS;
    private static final double SPEAR_PULL_RADIUS = 8.0D;
    private static final double SPEAR_CORE_RADIUS = 1.0D;
    static final ResourceKey<DamageType> SPEAR_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "grudge_remains_black_hole"));
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_black_hole"));

    private final Set<UUID> returnedPlayers = new HashSet<>();
    private UUID spearOwner;

    public NewbornBlackHoleEntity(EntityType<? extends NewbornBlackHoleEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void spawn(ServerLevel level, NewbornEntity newborn) {
        var blackHole = Spd.NEWBORN_BLACK_HOLE.get().create(level);
        if (blackHole != null) {
            blackHole.setPos(newborn.getX(), newborn.getY() + 1.1D, newborn.getZ());
            level.addFreshEntity(blackHole);
        }
    }

    static void spawnFromSpear(ServerLevel level, Vec3 center, Player owner) {
        var blackHole = Spd.GRUDGE_REMAINS_BLACK_HOLE.get().create(level);
        if (blackHole != null) {
            blackHole.spearOwner = owner.getUUID();
            blackHole.setPos(center);
            level.addFreshEntity(blackHole);
        }
    }

    public boolean isFromSpear() {
        return getType() == Spd.GRUDGE_REMAINS_BLACK_HOLE.get();
    }

    public float getSpearVisualScale() {
        if (!isFromSpear() || tickCount <= SPEAR_EFFECT_TICKS) {
            return 0.5F;
        }
        float progress = Math.min(1.0F, (tickCount - SPEAR_EFFECT_TICKS) / (float) SPEAR_COLLAPSE_TICKS);
        float remaining = 1.0F - progress;
        return 0.5F * remaining * remaining * (3.0F - 2.0F * remaining);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        boolean fromSpear = isFromSpear();
        if (fromSpear ? tickCount >= SPEAR_LIFETIME_TICKS : tickCount > LIFETIME_TICKS) {
            discard();
            return;
        }
        Player owner = fromSpear && spearOwner != null ? level.getServer().getPlayerList().getPlayer(spearOwner) : null;

        double radius = fromSpear ? SPEAR_PULL_RADIUS : PULL_RADIUS;
        double core = fromSpear ? SPEAR_CORE_RADIUS : CORE_RADIUS;
        Vec3 center = position();
        var damage = level.damageSources().source(fromSpear ? SPEAR_DAMAGE : DAMAGE, this, owner);
        if (fromSpear) {
            var bounds = AABB.ofSize(center, 2 * core, 2 * core, 2 * core);
            for (var part : GazePart.closestParts(level, bounds, center, core, false)) {
                if (canSpearDamage(owner, spearOwner, part.getParent())) part.hurt(damage, 3.0F);
            }
        }
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                AABB.ofSize(center, 2 * radius, 2 * radius, 2 * radius),
                target -> canPull(target) && (!fromSpear || !(target instanceof ForgingGazeEntity)
                        && canSpearDamage(owner, spearOwner, target)))) {
            Vec3 offset = center.subtract(target.getBoundingBox().getCenter());
            double distanceSqr = offset.lengthSqr();
            double coreDistanceSqr = fromSpear
                    ? distanceToHitboxSqr(center, target.getBoundingBox()) : distanceSqr;
            if (coreDistanceSqr <= core * core) {
                if (!fromSpear && target instanceof ServerPlayer player) {
                    returnToOverworld(level, player);
                    continue;
                }
                target.hurt(damage, fromSpear ? 3.0F : 30.0F);
            }
            if (distanceSqr <= radius * radius && target.isAlive() && target.level() == level) {
                pull(target, offset, Math.sqrt(distanceSqr), radius, fromSpear);
            }
        }
    }

    private static double distanceToHitboxSqr(Vec3 center, AABB hitbox) {
        return center.distanceToSqr(
                Mth.clamp(center.x, hitbox.minX, hitbox.maxX),
                Mth.clamp(center.y, hitbox.minY, hitbox.maxY),
                Mth.clamp(center.z, hitbox.minZ, hitbox.maxZ));
    }

    private boolean canPull(LivingEntity target) {
        return target.isAlive() && !(target instanceof ArmorStand)
                && (!(target instanceof Player player) || !(player.isCreative() || player.isSpectator()
                        || returnedPlayers.contains(player.getUUID())));
    }

    private static boolean canSpearDamage(Player owner, UUID ownerId, LivingEntity target) {
        if (ownerId != null && target.getUUID().equals(ownerId)) {
            return false;
        }
        if (owner == null) {
            return !(target instanceof Player);
        }
        if (target == owner || target.isAlliedTo(owner) || owner.isAlliedTo(target)) {
            return false;
        }
        return target instanceof Player player ? owner.canHarmPlayer(player) : true;
    }

    private static void pull(LivingEntity target, Vec3 offset, double distance, double radius, boolean fromSpear) {
        if (target.isPassenger()) {
            target.stopRiding();
        }
        // Converge on the center without shooting through it when already inside the core.
        double speed = Math.min(distance * 0.7D,
                (fromSpear ? 0.35D : 0.55D) + (fromSpear ? 0.65D : 0.95D) * (1.0D - distance / radius));
        Vec3 inward = distance > 1.0E-5D ? offset.scale(speed / distance) : Vec3.ZERO;
        if (target instanceof Player) {
            target.setDeltaMovement(target.getDeltaMovement().scale(0.18D).add(inward));
            target.hurtMarked = true;
        } else {
            // No-AI mobs do not integrate velocity; move through vanilla collision handling.
            target.move(MoverType.SELF, inward);
            target.setDeltaMovement(target.getDeltaMovement().scale(0.18D));
        }
        target.fallDistance = 0;
    }

    private void returnToOverworld(ServerLevel level, ServerPlayer player) {
        ServerLevel overworld = level.getServer().overworld();
        Vec3 spawn = Vec3.atBottomCenterOf(player.adjustSpawnLocation(overworld, overworld.getSharedSpawnPos()));
        player.teleportTo(overworld, spawn.x, spawn.y, spawn.z, Set.of(), player.getYRot(), player.getXRot());
        if (player.level() == overworld) {
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0;
            player.hurtMarked = true;
            DawnOrbItem.deliverPending(player);
            // In the Overworld the safe spawn may itself be in range of this black hole.
            returnedPlayers.add(player.getUUID());
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("SpearOwner")) {
            spearOwner = tag.getUUID("SpearOwner");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (spearOwner != null) {
            tag.putUUID("SpearOwner", spearOwner);
        }
    }
}
