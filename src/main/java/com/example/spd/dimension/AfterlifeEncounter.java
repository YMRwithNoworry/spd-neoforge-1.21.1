package com.example.spd.dimension;

import com.example.spd.Spd;
import com.example.spd.entity.NewbornEntity;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** One encounter per occupied visit, shared by everyone in the Afterlife. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class AfterlifeEncounter {
    private static final int SPAWN_DELAY = 10 * 20;
    private static final int RETRY_INTERVAL = 20;
    private static final Map<ServerLevel, AfterlifeEncounter> ENCOUNTERS = new IdentityHashMap<>();

    private long spawnAt;
    private NewbornEntity boss;

    private AfterlifeEncounter(long spawnAt) {
        this.spawnAt = spawnAt;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(AfterlifeCommands.AFTERLIFE)) {
            return;
        }

        ServerPlayer anchor = level.players().stream()
                .filter(player -> player.isAlive() && !player.isSpectator())
                .findFirst().orElse(null);
        if (anchor == null) {
            clear(level);
            return;
        }

        long now = level.getGameTime();
        AfterlifeEncounter encounter = ENCOUNTERS.computeIfAbsent(level,
                ignored -> new AfterlifeEncounter(now + SPAWN_DELAY));
        if (encounter.boss == null && now >= encounter.spawnAt) {
            encounter.boss = spawnNear(level, anchor);
            encounter.spawnAt = now + RETRY_INTERVAL;
        }
    }

    private static NewbornEntity spawnNear(ServerLevel level, ServerPlayer player) {
        NewbornEntity boss = Spd.NEWBORN.get().create(level);
        if (boss == null) {
            return null;
        }
        // Prefer a spot in front of the player, then try the other directions on the same ring.
        double yaw = Math.toRadians(player.getYRot());
        for (int step = 0; step < 8; step++) {
            double angle = yaw + step * Math.PI / 4;
            BlockPos column = BlockPos.containing(player.getX() - 8 * Math.sin(angle), 0,
                    player.getZ() + 8 * Math.cos(angle));
            if (!level.hasChunkAt(column)) {
                continue;
            }
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (ground.getY() <= level.getMinBuildHeight()) {
                continue;
            }
            Vec3 position = Vec3.atBottomCenterOf(ground);
            float facing = (float) Math.toDegrees(Math.atan2(position.x - player.getX(), player.getZ() - position.z));
            boss.moveTo(position.x, position.y, position.z, facing, 0);
            if (level.getWorldBorder().isWithinBounds(boss.getBoundingBox())
                    && level.noCollision(boss) && !level.containsAnyLiquid(boss.getBoundingBox())) {
                boss.markEncounterSpawn();
                return level.addFreshEntity(boss) ? boss : null;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        clear(event.getLevel());
    }

    private static void clear(net.minecraft.world.level.LevelAccessor level) {
        AfterlifeEncounter previous = ENCOUNTERS.remove(level);
        if (previous != null && previous.boss != null) {
            previous.boss.discard();
        }
    }
}
