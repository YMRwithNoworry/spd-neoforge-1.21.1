package com.example.spd.fog;

import com.example.spd.Spd;
import com.example.spd.difficulty.SpdDifficultyState;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.network.FogChunkPayload;
import com.example.spd.weather.BloodRainGrowth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-owned per-player fog chunks, spawn suppression, and SPD-mob replenishment. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class FogZoneEvents {
    private static final int FOG_RADIUS_CHUNKS = 1;
    private static final int MAX_SPD_MOBS_PER_CHUNK = 4;
    private static final int FOG_SPAWN_INTERVAL_TICKS = 200;
    private static final int SPAWNS_PER_INTERVAL = 1;
    private static final int SPAWN_ATTEMPTS = 12;
    private static final double MIN_PLAYER_DISTANCE_SQR = 16.0D;

    private static final Map<UUID, FogZone> PLAYER_ZONES = new HashMap<>();
    private static final Map<FogZone, Integer> ACTIVE_ZONES = new HashMap<>();

    private FogZoneEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            syncPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            removePlayerZone(player.getUUID());
            syncPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        removePlayerZone(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PLAYER_ZONES.clear();
        ACTIVE_ZONES.clear();
    }

    @SubscribeEvent
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (!isAutomaticSpawn(event.getSpawnType())) {
            return;
        }
        ServerLevel level = event.getLevel().getLevel();
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (!BloodRainGrowth.isInfectedTerrain(level, pos)) {
            return;
        }
        FogZone zone = new FogZone(level.dimension(), pos.getX() >> 4, pos.getZ() >> 4);
        if (!ACTIVE_ZONES.containsKey(zone)) {
            return;
        }
        if (SpdPrey.isSpdEntity(event.getEntity()) && !isSpawnCapReached(level, pos)) {
            return;
        }
        event.setSpawnCancelled(true);
        event.setCanceled(true);
    }

    /** Checks the shared per-chunk SPD population limit. */
    public static boolean isSpawnCapReached(ServerLevel level, BlockPos pos) {
        FogZone zone = new FogZone(level.dimension(), pos.getX() >> 4, pos.getZ() >> 4);
        return countSpdMobs(level, zone) >= MAX_SPD_MOBS_PER_CHUNK;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % FOG_SPAWN_INTERVAL_TICKS != 0) {
            return;
        }
        for (FogZone zone : List.copyOf(ACTIVE_ZONES.keySet())) {
            ServerLevel level = event.getServer().getLevel(zone.dimension());
            if (level != null) {
                topUpFogChunk(level, zone);
            }
        }
    }

    private static void syncPlayer(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        int centerChunkX = player.getBlockX() >> 4;
        int centerChunkZ = player.getBlockZ() >> 4;
        UUID playerId = player.getUUID();
        FogZone current = PLAYER_ZONES.get(playerId);
        if (current != null
                && current.dimension().equals(level.dimension())
                && Math.abs(current.chunkX() - centerChunkX) <= FOG_RADIUS_CHUNKS
                && Math.abs(current.chunkZ() - centerChunkZ) <= FOG_RADIUS_CHUNKS) {
            return;
        }

        removePlayerZone(playerId);
        FogZone selected = new FogZone(
                level.dimension(),
                centerChunkX + player.getRandom().nextInt(3) - FOG_RADIUS_CHUNKS,
                centerChunkZ + player.getRandom().nextInt(3) - FOG_RADIUS_CHUNKS);
        PLAYER_ZONES.put(playerId, selected);
        ACTIVE_ZONES.merge(selected, 1, Integer::sum);
        PacketDistributor.sendToPlayer(
                player,
                new FogChunkPayload(level.dimension().location(), selected.chunkX(), selected.chunkZ()));
    }

    public static void summonFog(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        int chunkX = player.getBlockX() >> 4;
        int chunkZ = player.getBlockZ() >> 4;
        FogZone selected = new FogZone(level.dimension(), chunkX, chunkZ);
        removePlayerZone(player.getUUID());
        PLAYER_ZONES.put(player.getUUID(), selected);
        ACTIVE_ZONES.merge(selected, 1, Integer::sum);
        PacketDistributor.sendToPlayer(
                player,
                new FogChunkPayload(level.dimension().location(), selected.chunkX(), selected.chunkZ()));
    }

    private static void removePlayerZone(UUID playerId) {
        FogZone previous = PLAYER_ZONES.remove(playerId);
        if (previous == null) {
            return;
        }
        int references = ACTIVE_ZONES.getOrDefault(previous, 0);
        if (references <= 1) {
            ACTIVE_ZONES.remove(previous);
        } else {
            ACTIVE_ZONES.put(previous, references - 1);
        }
    }

    private static boolean isAutomaticSpawn(MobSpawnType type) {
        return type == MobSpawnType.NATURAL
                || type == MobSpawnType.CHUNK_GENERATION
                || type == MobSpawnType.STRUCTURE;
    }

    private static void topUpFogChunk(ServerLevel level, FogZone zone) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        int minX = zone.chunkX() << 4;
        int minZ = zone.chunkZ() << 4;
        BlockPos chunkOrigin = new BlockPos(minX, level.getMinBuildHeight(), minZ);
        if (!level.hasChunkAt(chunkOrigin)) {
            return;
        }
        int spdMobCount = countSpdMobs(level, zone);
        float spawnBudget = SPAWNS_PER_INTERVAL * SpdDifficultyState.current().spawnRateMultiplier();
        int requestedSpawns = (int) spawnBudget;
        if (level.random.nextFloat() < spawnBudget - requestedSpawns) {
            requestedSpawns++;
        }
        int spawnSlots = Math.min(requestedSpawns, Math.max(0, MAX_SPD_MOBS_PER_CHUNK - spdMobCount));
        for (int spawned = 0; spawned < spawnSlots; spawned++) {
            if (spawnFogMob(level, zone)) {
                spdMobCount++;
            }
        }
    }

    private static int countSpdMobs(ServerLevel level, FogZone zone) {
        int minX = zone.chunkX() << 4;
        int minZ = zone.chunkZ() << 4;
        AABB bounds = new AABB(
                minX,
                level.getMinBuildHeight(),
                minZ,
                minX + 16.0D,
                level.getMaxBuildHeight(),
                minZ + 16.0D);
        return level.getEntitiesOfClass(Mob.class, bounds, SpdPrey::isSpdEntity).size();
    }

    private static boolean spawnFogMob(ServerLevel level, FogZone zone) {
        int minX = zone.chunkX() << 4;
        int minZ = zone.chunkZ() << 4;
        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            int x = minX + level.random.nextInt(16);
            int z = minZ + level.random.nextInt(16);
            BlockPos surface = level.getHeightmapPos(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    new BlockPos(x, level.getMinBuildHeight(), z));
            if (surface.getY() < level.getMinBuildHeight() + 2
                    || surface.getY() >= level.getMaxBuildHeight() - 2
                    || !level.hasChunkAt(surface)) {
                continue;
            }

            BlockPos below = surface.below();
            BlockPos spawnPos;
            EntityType<? extends Mob> type;
            if (level.getFluidState(below).is(FluidTags.WATER)) {
                spawnPos = surface.below(2);
                if (!level.getFluidState(spawnPos).is(FluidTags.WATER)
                        || !level.getFluidState(spawnPos.above()).is(FluidTags.WATER)) {
                    continue;
                }
                type = Spd.ABYSSAL_DROWNED.get();
            } else {
                BlockState ground = level.getBlockState(below);
                if (!ground.isFaceSturdy(level, below, Direction.UP)
                        || !level.getFluidState(below).isEmpty()
                        || !level.getFluidState(surface).isEmpty()) {
                    continue;
                }
                spawnPos = surface;
                type = chooseGroundMob(level);
            }

            if (!BloodRainGrowth.isInfectedTerrain(level, spawnPos)) {
                continue;
            }

            double xPos = x + 0.5D;
            double zPos = z + 0.5D;
            if (isTooCloseToPlayer(level, xPos, zPos)) {
                continue;
            }
            Mob mob = type.create(level);
            if (mob == null) {
                continue;
            }
            mob.moveTo(xPos, spawnPos.getY(), zPos, level.random.nextFloat() * 360.0F, 0.0F);
            if (!mob.checkSpawnObstruction(level) || !level.noCollision(mob)) {
                mob.discard();
                continue;
            }
            // The difficulty multiplier is applied in the refill loop; EVENT avoids duplicate extras
            // from the shared natural-spawn hook exceeding this chunk's population cap.
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), MobSpawnType.EVENT, null);
            if (mob.isSpawnCancelled()) {
                mob.discard();
                continue;
            }
            if (level.addFreshEntity(mob)) {
                return true;
            }
            mob.discard();
        }
        return false;
    }

    private static EntityType<? extends Mob> chooseGroundMob(ServerLevel level) {
        return switch (level.random.nextInt(4)) {
            case 0 -> Spd.MOLD_ZOMBIE.get();
            case 1 -> Spd.MOLD_HUSK.get();
            case 2 -> Spd.GRUDGE_REMAINS_CRAWLER.get();
            default -> Spd.CRIMSON_RIPPER.get();
        };
    }

    private static boolean isTooCloseToPlayer(ServerLevel level, double x, double z) {
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - x;
            double dz = player.getZ() - z;
            if (dx * dx + dz * dz < MIN_PLAYER_DISTANCE_SQR) {
                return true;
            }
        }
        return false;
    }

    private record FogZone(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
    }
}
