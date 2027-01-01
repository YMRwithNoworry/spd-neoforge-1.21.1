package com.example.spd.entity.ai;

import com.example.spd.sound.SpdSounds;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 只查询已加载区块；落点必须容得下实际体型，并有可站立的地面。 */
public final class DreamerCombat {
    private static final int SEARCHES_PER_LEVEL_TICK = 4;
    private static final int MAX_CANDIDATES = 12;
    private static final Map<ServerLevel, Budget> BUDGETS = new WeakHashMap<>();
    private static final class Budget { long tick = Long.MIN_VALUE; int remaining; }
    private DreamerCombat() {}

    public static boolean isAttackable(@Nullable Player player, Level level) {
        return player != null && player.level() == level && player.isAlive() && !player.isRemoved()
                && !player.isSpectator() && !player.isCreative();
    }

    public static boolean acquireTeleportBudget(ServerLevel level) {
        Budget budget = BUDGETS.computeIfAbsent(level, key -> new Budget());
        if (budget.tick != level.getGameTime()) {
            budget.tick = level.getGameTime();
            budget.remaining = SEARCHES_PER_LEVEL_TICK;
        }
        if (budget.remaining <= 0) return false;
        budget.remaining--;
        return true;
    }

    @Nullable
    public static Vec3 findBehind(Mob mob, LivingEntity target) {
        Vec3 back = Vec3.directionFromRotation(0, target.getYRot()).scale(-1);
        Vec3 side = new Vec3(-back.z, 0, back.x);
        for (int index = 0; index < MAX_CANDIDATES; index++) {
            double distance = 2.0D + (index / 4) * 0.35D;
            double lateral = index == 0 ? 0 : (mob.getRandom().nextDouble() - 0.5D) * 2.4D;
            Vec3 raw = target.position().add(back.scale(distance)).add(side.scale(lateral));
            Vec3 safe = findStandingPosition(mob, raw);
            if (safe != null && safe.distanceToSqr(mob.position()) >= 0.25D) return safe;
        }
        return null;
    }

    @Nullable
    public static Vec3 findEvade(Mob mob, Player attacker) {
        double start = Math.atan2(mob.getZ() - attacker.getZ(), mob.getX() - attacker.getX());
        double turn = mob.getRandom().nextBoolean() ? 1 : -1;
        for (int index = 0; index < MAX_CANDIDATES; index++) {
            double angle = start + turn * (0.7D + index * 0.45D);
            Vec3 raw = attacker.position().add(Math.cos(angle) * 5.0D, 0, Math.sin(angle) * 5.0D);
            Vec3 safe = findStandingPosition(mob, raw);
            if (safe != null && safe.distanceToSqr(mob.position()) >= 4.0D) return safe;
        }
        return null;
    }

    @Nullable
    public static Vec3 findStandingPosition(Mob mob, Vec3 raw) {
        if (!(mob.level() instanceof ServerLevel level)) return null;
        int y = Mth.floor(raw.y);
        for (int index = 0; index < 7; index++) {
            int offset = index == 0 ? 0 : (index + 1) / 2 * (index % 2 == 1 ? 1 : -1);
            Vec3 destination = new Vec3(raw.x, y + offset, raw.z);
            if (isSafe(mob, level, destination)) return destination;
        }
        return null;
    }

    public static boolean isSafe(Mob mob, ServerLevel level, Vec3 destination) {
        AABB box = mob.getBoundingBox().move(destination.subtract(mob.position()));
        if (box.minY <= level.getMinBuildHeight() || box.maxY >= level.getMaxBuildHeight()
                || box.minX < level.getWorldBorder().getMinX() || box.maxX > level.getWorldBorder().getMaxX()
                || box.minZ < level.getWorldBorder().getMinZ() || box.maxZ > level.getWorldBorder().getMaxZ()) return false;
        for (int x = Mth.floor(box.minX) >> 4; x <= Mth.floor(box.maxX) >> 4; x++) {
            for (int z = Mth.floor(box.minZ) >> 4; z <= Mth.floor(box.maxZ) >> 4; z++) {
                if (!level.getChunkSource().hasChunk(x, z)) return false;
            }
        }
        BlockPos feet = BlockPos.containing(destination);
        var ground = level.getBlockState(feet.below());
        if (ground.getCollisionShape(level, feet.below()).isEmpty() || dangerous(ground)
                || !level.getFluidState(feet.below()).isEmpty()) return false;
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ),
                Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
            if (!level.getFluidState(pos).isEmpty() || dangerous(level.getBlockState(pos))) return false;
        }
        return level.noCollision(mob, box);
    }

    private static boolean dangerous(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.CACTUS)
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.WITHER_ROSE);
    }

    /** A failed search leaves the mob in place. The caller budgets each search separately. */
    public static boolean blinkAround(ServerLevel level, Mob mob, LivingEntity target, double radius) {
        double start = mob.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < MAX_CANDIDATES; i++) {
            double angle = start + i * Math.PI * 2 / MAX_CANDIDATES;
            Vec3 raw = target.position().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            Vec3 point = findStandingPosition(mob, raw);
            if (point == null || mob.distanceToSqr(point) < 1) continue;
            AABB box = mob.getBoundingBox().move(point.subtract(mob.position()));
            if (!level.getEntitiesOfClass(LivingEntity.class, box, e -> e != mob && e.isAlive()).isEmpty()) continue;
            level.sendParticles(ParticleTypes.PORTAL, mob.getX(), mob.getY(0.5), mob.getZ(), 18, .3, .6, .3, .15);
            moveExistingMob(level, mob, point);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, point.x, mob.getY(0.5), point.z, 22, .4, .8, .4, .08);
            level.playSound(null, point.x, point.y, point.z, SpdSounds.GRIEVEWRAITH_BLINK.get(),
                    SoundSource.HOSTILE, .8F, 1F);
            return true;
        }
        return false;
    }

    public static void moveExistingMob(ServerLevel level, Mob mob, Vec3 destination) {
        mob.getNavigation().stop();
        mob.teleportTo(destination.x, destination.y, destination.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.fallDistance = 0;
        mob.getSensing().tick();
        level.getChunkSource().broadcastAndSend(mob, new ClientboundTeleportEntityPacket(mob));
    }
}
