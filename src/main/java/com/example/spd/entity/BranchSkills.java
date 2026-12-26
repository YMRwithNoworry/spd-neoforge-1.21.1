package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.DreamerCombat;
import com.example.spd.entity.ai.SpdPrey;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class BranchSkills {
    private static final String SUMMONER = "SpdBranchSummoner";
    private static final int[] FLOOR_OFFSETS = {0, -1, 1, -2, 2, -3, 3, -4, 4};

    private BranchSkills() {}

    static void roar(ServerLevel level, BranchEntity owner, Player player) {
        int pursuing = 0;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(80),
                e -> e != owner && e.isAlive() && !e.isSpectator() && owner.distanceToSqr(e) <= 6400)) {
            // Only this branch's nearby reinforcements count. Wildlife and underground mobs never block a wave.
            if (player != null && target instanceof Mob mob && mob.getTarget() == player
                    && mob.distanceToSqr(player) <= 16 * 16 && mob.getPersistentData().hasUUID(SUMMONER)
                    && owner.getUUID().equals(mob.getPersistentData().getUUID(SUMMONER))) pursuing++;
            if (SpdPrey.isSpdEntity(target)) continue;
            target.addEffect(new MobEffectInstance(Spd.BEWILDERMENT, 100), owner);
            if (!(target instanceof Player) || BranchControl.restricted(target.getUseItem())) target.stopUsingItem();
        }
        level.sendParticles(ParticleTypes.SONIC_BOOM, owner.getX(), owner.getEyeY(), owner.getZ(), 8, 1, 1, 1, 0);
        if (DreamerCombat.isAttackable(player, level) && !owner.isAlliedTo(player)) {
            summonBehind(level, owner, player, 5 + level.random.nextInt(2) - pursuing);
        }
    }

    private static Mob randomMob(ServerLevel level) {
        List<EntityType<? extends Mob>> pool = List.of(Spd.MOLD_ZOMBIE.get(), Spd.MOLD_HUSK.get(),
                Spd.ABYSSAL_DROWNED.get(), Spd.GRUDGE_GUARDIAN.get(), Spd.GRIEVEWRAITH.get(), Spd.CRIMSON_RIPPER.get());
        return pool.get(level.random.nextInt(pool.size())).create(level);
    }

    static void convert(ServerLevel level, LivingEntity target) {
        Mob mob = randomMob(level);
        if (mob == null) return;
        mob.moveTo(target.getX(), target.getY(), target.getZ(), target.getYRot(), 0);
        if (level.addFreshEntity(mob)) {
            level.sendParticles(ParticleTypes.SCULK_SOUL, mob.getX(), mob.getY(0.5), mob.getZ(), 18, 0.4, 0.6, 0.4, 0.05);
            target.discard();
        }
    }

    private static void summonBehind(ServerLevel level, BranchEntity owner, Player player, int remaining) {
        Set<BlockPos> tried = new HashSet<>();
        int searches = 0;
        for (int i = 0; i < 96 && remaining > 0 && searches < 24; i++) {
            // Prefer the rear arc at 8–12 blocks, then widen the search on cramped terrain.
            float arc = i < 48 ? 65 : 88;
            float yaw = player.getYRot() + 180 + (level.random.nextFloat() * 2 - 1) * arc;
            double radius = i < 48 ? 8.5 + level.random.nextDouble() * 3 : 5.5 + level.random.nextDouble() * 8;
            BlockPos column = BlockPos.containing(player.position().add(Vec3.directionFromRotation(0, yaw).scale(radius)));
            if (!tried.add(column) || !level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) continue;
            for (int offset : FLOOR_OFFSETS) {
                BlockPos pos = column.above(offset);
                boolean water = player.isInWater() && level.getFluidState(pos).is(FluidTags.WATER);
                if (!water && (!level.getFluidState(pos).isEmpty()
                        || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP))) continue;
                Vec3 feet = Vec3.atBottomCenterOf(pos);
                if (feet.add(0, 1, 0).subtract(player.getEyePosition()).dot(player.getLookAngle()) >= 0) continue;
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
                Mob mob = water ? Spd.ABYSSAL_DROWNED.get().create(level)
                        : level.random.nextBoolean() ? Spd.MOLD_HUSK.get().create(level) : Spd.CRIMSON_RIPPER.get().create(level);
                if (mob == null) break;
                mob.moveTo(feet.x, feet.y, feet.z, yaw + 180, 0);
                if (!level.noCollision(mob) || (!water && level.containsAnyLiquid(mob.getBoundingBox()))
                        || !level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(0.35)).isEmpty()) continue;
                if (!mob.canAttack(player)) break;
                mob.setTarget(player);
                if (mob.getTarget() != player) break;
                if (mob instanceof AbyssalDrownedEntity drowned) {
                    drowned.prepareSwimNavigation();
                } else {
                    mob.setOnGround(true);
                }
                searches++;
                Path path = mob.getNavigation().createPath(player, 1);
                if (path == null || !path.canReach()) break;
                mob.getPersistentData().putUUID(SUMMONER, owner.getUUID());
                if (level.addFreshEntity(mob)) {
                    mob.getNavigation().moveTo(path, 1.1);
                    level.sendParticles(ParticleTypes.SCULK_SOUL, feet.x, feet.y + 0.8, feet.z, 12, 0.3, 0.5, 0.3, 0.04);
                    remaining--;
                }
                break;
            }
        }
    }

    static void condemn(ServerLevel level, BranchEntity owner, Vec3 center) {
        Set<LivingEntity> hit = new HashSet<>();
        strike(level, owner, center, hit);
        Set<BlockPos> points = new HashSet<>();
        for (int i = 0; i < 128 && points.size() < 5; i++) {
            // Narrow the search on small islands or at the edge of loaded terrain.
            int radius = i < 48 ? 80 : i < 96 ? 24 : 8;
            BlockPos column = owner.blockPosition().offset(level.random.nextIntBetweenInclusive(-radius, radius),
                    0, level.random.nextIntBetweenInclusive(-radius, radius));
            if (!level.hasChunkAt(column)) continue;
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            // A flying target may be more than 80 blocks above the entire landscape.
            if (i >= 96 && (pos.getY() <= level.getMinBuildHeight() || !pos.closerToCenterThan(owner.position(), 80))) {
                pos = column.below(6);
            }
            Vec3 point = Vec3.atBottomCenterOf(pos);
            if (pos.getY() <= level.getMinBuildHeight() || owner.distanceToSqr(point) > 6400
                    || point.distanceToSqr(center) < 4 || !level.getWorldBorder().isWithinBounds(pos)) continue;
            if (points.add(pos)) strike(level, owner, point, hit);
        }
    }

    private static void strike(ServerLevel level, BranchEntity owner, Vec3 point, Set<LivingEntity> hit) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.setPos(point);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y + 0.4, point.z, 60, 0.8, 0.6, 0.8, 0.35);
        AABB area = new AABB(point, point).inflate(1.5, 0.5, 1.5).expandTowards(0, 4, 0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e != owner && e.isAlive() && !e.isSpectator())) {
            if (!hit.add(target)) continue;
            target.hurt(level.damageSources().lightningBolt(), target instanceof Player ? 15 : 30);
            if (target.isAlive()) target.addEffect(new MobEffectInstance(Spd.PARALYSIS, 100), owner);
        }
    }
}
