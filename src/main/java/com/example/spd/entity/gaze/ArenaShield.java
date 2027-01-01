package com.example.spd.entity.gaze;

import com.example.spd.entity.ai.SpdPrey;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ArenaShield {
    // Includes the far corners of the grandstand. Also used by arena_shield.fsh.
    private static final int RADIUS = 68;
    private final Map<LivingEntity, Integer> launched = new HashMap<>();

    public static boolean containsPlayer(ForgingGazeEntity boss, Player player) {
        return player.isAlive() && !player.isSpectator() && player.getY() >= boss.getY() - 4
                && boss.distanceToSqr(player) <= RADIUS * RADIUS;
    }

    static void gather(ServerLevel level, ForgingGazeEntity boss) {
        int slot = 0;
        for (var player : level.players()) {
            if (!containsPlayer(boss, player)) continue;
            // Leave space for the furnace body and spread the party across the central paving.
            for (int attempt = 0; attempt < 80; attempt++) {
                int index = slot++ % 80;
                // Approach obliquely so the protruding furnace core cannot obscure the eye.
                int side = index % 2 == 0 ? 1 : -1;
                double angle = side * Math.toRadians(40 + (index / 2 % 10) * 14);
                int radius = 16 + index / 20 * 2;
                BlockPos pos = boss.blockPosition().offset((int) Math.round(radius * Math.sin(angle)), 0,
                        (int) Math.round(radius * Math.cos(angle)));
                Vec3 target = Vec3.atBottomCenterOf(pos);
                if (!level.getBlockState(pos.below()).entityCanStandOn(level, pos.below(), player)
                        || !level.noCollision(player, player.getBoundingBox().move(target.subtract(player.position())))
                        || !level.getFluidState(pos).isEmpty()) continue;
                player.stopRiding();
                player.setDeltaMovement(Vec3.ZERO);
                player.fallDistance = 0;
                player.teleportTo(level, target.x, target.y, target.z, Set.of(),
                        (float) Math.toDegrees(Math.atan2(target.x - boss.getX(), boss.getZ() - target.z)), -32);
                break;
            }
        }
    }

    void tick(ServerLevel level, ForgingGazeEntity boss, boolean opening) {
        // Only inspect impacts after the victim has had a movement tick of its own.
        launched.entrySet().removeIf(entry -> {
            LivingEntity mob = entry.getKey();
            if (!mob.isAlive() || mob.level() != level) return true;
            int age = mob.tickCount - entry.getValue();
            if (age <= 0) return false;
            if (mob.horizontalCollision || mob.verticalCollision) {
                mob.kill();
                return true;
            }
            return age >= 32;
        });
        if (!opening && boss.tickCount % 4 != 0) return;
        Vec3 center = boss.position();
        AABB area = new AABB(center.add(-RADIUS, -3, -RADIUS), center.add(RADIUS, RADIUS, RADIUS));
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (mob instanceof Player || mob instanceof ArmorStand || !mob.isAlive() || SpdPrey.isSpdEntity(mob)
                    || mob.getBoundingBox().distanceToSqr(center) > RADIUS * RADIUS) continue;
            Vec3 delta = mob.position().subtract(center);
            Vec3 direction = new Vec3(delta.x, Math.max(2, delta.y), delta.z).normalize();
            mob.stopRiding();
            mob.setDeltaMovement(direction.scale(3.4).add(0, .55, 0));
            mob.hurtMarked = true;
            launched.putIfAbsent(mob, mob.tickCount);
        }
    }
}
