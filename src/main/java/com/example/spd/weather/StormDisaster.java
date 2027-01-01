package com.example.spd.weather;

import com.example.spd.Spd;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class StormDisaster {
    public static final Vec3 CLEAR = new Vec3(0, -2048, 0);
    private static final int MAX_BLOCKS = 36;
    private static final int MAX_ORBS = 10;
    private static final List<FallingBlockEntity> debris = new ArrayList<>();
    private static final List<BallLightning> orbs = new ArrayList<>();
    private static BlockPos center;
    private static Vec3 eye = CLEAR;
    private static Vec3 velocity;
    private static Vec3 targetVelocity;
    private static int changeCourseAt;
    private static int remaining;
    private static int age;

    private StormDisaster() {}

    public static boolean active() {
        return remaining > 0;
    }

    public static int secondsLeft() {
        return (remaining + 19) / 20;
    }

    public static boolean start(ServerLevel level, Vec3 origin, float yaw, int seconds) {
        if (level.dimension() != Level.OVERWORLD) return false;
        Vec3 direction = Vec3.directionFromRotation(0, yaw);
        for (int distance = 56; distance >= 16; distance -= 8) {
            var column = BlockPos.containing(origin.add(direction.scale(distance)));
            if (!level.isPositionEntityTicking(column) || !level.getWorldBorder().isWithinBounds(column)) continue;
            var base = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (base.getY() <= level.getMinBuildHeight()) continue;
            SpdAcidRain.stop(level.getServer(), "雷涡来临");
            stop(level.getServer());
            center = base;
            eye = Vec3.atBottomCenterOf(base);
            age = 0;
            chooseCourse(level);
            velocity = targetVelocity;
            remaining = seconds * 20;
            for (var player : level.players()) {
                player.setData(Spd.STORM_CENTER, eye);
                player.sendSystemMessage(Component.literal("雷涡降临，远离落地的球状闪电！"));
            }
            return true;
        }
        return false;
    }

    public static void stop(MinecraftServer server) {
        if (!active()) return;
        remaining = 0;
        eye = CLEAR;
        // Falling blocks always retain gravity, including after a chunk unload.
        debris.clear();
        for (var orb : orbs) orb.discard();
        orbs.clear();
        for (var player : server.overworld().players()) player.setData(Spd.STORM_CENTER, CLEAR);
    }

    @SubscribeEvent
    public static void shutdown(ServerStoppingEvent event) {
        stop(event.getServer());
    }

    private static void sync(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.setData(Spd.STORM_CENTER, player.level().dimension() == Level.OVERWORLD ? eye : CLEAR);
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { sync(event); }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) { sync(event); }

    @SubscribeEvent
    public static void changeWorld(PlayerEvent.PlayerChangedDimensionEvent event) { sync(event); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        if (!active()) {
            if (SpdAcidRain.isActive() || level.getGameTime() % 1200 != 0 || level.players().isEmpty()) return;
            if (level.random.nextInt(level.isThundering() ? 12 : 60) != 0) return;
            var player = level.players().get(level.random.nextInt(level.players().size()));
            if (!player.isSpectator()) start(level, player.position(), player.getYRot(), 120);
            return;
        }
        if (remaining == 1) {
            stop(event.getServer());
            return;
        }
        remaining--;
        age++;
        if (!level.isPositionEntityTicking(center)) {
            stop(event.getServer());
            return;
        }
        move(level);
        if (age % 44 == 1) strike(level);
        if (age % 2 == 0) {
            rotate();
            if (debris.size() < MAX_BLOCKS) lift(level);
        }
        if (age % 32 == 1 || (age < 60 && age % 8 == 0)) {
            orbs.removeIf(BallLightning::isRemoved);
            if (orbs.size() < MAX_ORBS) spawnOrb(level);
        }
    }

    private static void chooseCourse(ServerLevel level) {
        double angle = level.random.nextDouble() * Math.PI * 2;
        double speed = .06 + level.random.nextDouble() * .16;
        targetVelocity = new Vec3(Math.cos(angle) * speed, 0, Math.sin(angle) * speed);
        changeCourseAt = age + 60 + level.random.nextInt(81);
    }

    private static void move(ServerLevel level) {
        if (age >= changeCourseAt) chooseCourse(level);
        velocity = velocity.lerp(targetVelocity, .08);
        Vec3 next = eye.add(velocity);
        BlockPos column = BlockPos.containing(next);
        if (column.getX() != center.getX() || column.getZ() != center.getZ()) {
            // Turn back at simulation boundaries without requesting any new chunks.
            if (!level.isPositionEntityTicking(column) || !level.getWorldBorder().isWithinBounds(column)) {
                velocity = velocity.reverse();
                targetVelocity = velocity;
                changeCourseAt = age + 30;
                return;
            }
            center = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        }
        eye = next.add(0, Mth.clamp(center.getY() - next.y, -.35, .35), 0);
        if (age % 4 == 0) {
            for (var player : level.players()) player.setData(Spd.STORM_CENTER, eye);
        }
    }

    private static void strike(ServerLevel level) {
        double angle = level.random.nextDouble() * Math.PI * 2;
        int radius = 18 + level.random.nextInt(17);
        var column = center.offset((int)(Math.cos(angle) * radius), 0, (int)(Math.sin(angle) * radius));
        if (!level.isPositionEntityTicking(column) || !level.getWorldBorder().isWithinBounds(column)) return;
        var bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        var ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
        bolt.setPos(Vec3.atBottomCenterOf(ground));
        level.addFreshEntity(bolt);
    }

    private static void lift(ServerLevel level) {
        int x = center.getX() + level.random.nextInt(17) - 8;
        int z = center.getZ() + level.random.nextInt(17) - 8;
        if (!level.hasChunksAt(x - 1, z - 1, x + 1, z + 1)) return;
        var pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        if (Math.abs(pos.getY() - center.getY()) > 12 || !level.getWorldBorder().isWithinBounds(pos)) return;
        var state = level.getBlockState(pos);
        if (state.hasBlockEntity() || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0
                || !state.isCollisionShapeFullBlock(level, pos)) return;
        var block = FallingBlockEntity.fall(level, pos, state);
        if (!block.isAddedToLevel()) {
            if (level.isEmptyBlock(pos)) level.setBlockAndUpdate(pos, state);
            return;
        }
        block.setDeltaMovement(0, .64, 0);
        block.hurtMarked = true;
        debris.add(block);
    }

    private static void rotate() {
        for (var it = debris.iterator(); it.hasNext();) {
            var block = it.next();
            if (block.isRemoved() || block.time >= 74) {
                it.remove();
                continue;
            }
            Vec3 rel = block.position().subtract(eye);
            double radius = 4 + (block.getId() & 3) + block.time * .075;
            double angle = Math.atan2(rel.z, rel.x) + .16;
            double dx = (Math.cos(angle) * radius - rel.x) * .5;
            double dz = (Math.sin(angle) * radius - rel.z) * .5;
            block.setDeltaMovement(Mth.clamp(dx, -1.3, 1.3), .39 + .12 * Math.sin(angle),
                    Mth.clamp(dz, -1.3, 1.3));
            block.hurtMarked = true;
        }
    }

    private static void spawnOrb(ServerLevel level) {
        double angle = age * 2.4;
        double radius = 14 + level.random.nextInt(23);
        var pos = center.offset((int)(Math.cos(angle) * radius), 0, (int)(Math.sin(angle) * radius));
        if (!level.isPositionEntityTicking(pos) || !level.getWorldBorder().isWithinBounds(pos)) return;
        var orb = Spd.BALL_LIGHTNING.get().create(level);
        if (orb == null) return;
        double y = Math.max(center.getY() + 30 + level.random.nextInt(14),
                level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) + 8);
        orb.setPos(pos.getX() + .5, y, pos.getZ() + .5);
        if (level.addFreshEntity(orb)) orbs.add(orb);
    }
}
