package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.worldgen.SpdBiomes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SoldierPatrols extends SavedData {
    private static final ResourceLocation ARENA = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "ruined_arena");
    private final Set<Long> visited = new HashSet<>();

    private static SoldierPatrols load(CompoundTag tag, HolderLookup.Provider provider) {
        SoldierPatrols data = new SoldierPatrols();
        for (long key : tag.getLongArray("Visited")) data.visited.add(key);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putLongArray("Visited", visited.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()
                || !(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || player.tickCount % 10 != 0 || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        BlockPos pos = player.blockPosition();
        var arena = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ARENA);
        if (arena != null) {
            var start = level.structureManager().getStructureWithPieceAt(pos, arena);
            if (start.isValid()) {
                var data = level.getDataStorage().computeIfAbsent(
                        new Factory<>(SoldierPatrols::new, SoldierPatrols::load), "spd_arena_patrols");
                var box = start.getBoundingBox();
                BlockPos center = box.getCenter().atY(box.minY() + 4);
                data.encounter(level, center);
                return;
            }
        }
        if (player.tickCount % 600 == 0 && level.getBiome(pos).is(SpdBiomes.CYST_HIGHLANDS)
                && level.random.nextInt(3) == 0 && level.getEntitiesOfClass(SoldierEntity.class,
                        player.getBoundingBox().inflate(96)).isEmpty()) {
            spawnWild(level, pos);
        }
    }

    private static void spawnWild(ServerLevel level, BlockPos pos) {
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2;
            int range = 40 + level.random.nextInt(25);
            BlockPos anchor = pos.offset((int) (Math.cos(angle) * range), 0, (int) (Math.sin(angle) * range));
            Vec3 dir = Vec3.directionFromRotation(0, level.random.nextInt(4) * 90F);
            List<SoldierEntity> patrol = prepare(level, anchor, dir, true);
            if (patrol.size() == 8) {
                patrol.forEach(level::addFreshEntity);
                return;
            }
        }
    }

    // 先确认完整队形的每一个落脚点，防止在悬崖两侧或水里刷出半支队伍。
    private static List<SoldierEntity> prepare(ServerLevel level, BlockPos anchor, Vec3 dir, boolean wild) {
        List<SoldierEntity> team = new ArrayList<>(8);
        for (int i = 0; i < 8; i++) {
            Vec3 offset = SoldierEntity.offset(i, dir);
            BlockPos feet = anchor.offset((int) Math.round(offset.x), 0, (int) Math.round(offset.z));
            if (wild) {
                if (!level.hasChunkAt(feet)) return List.of();
                feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet);
                if (!level.getBlockState(feet.below()).is(Spd.CYST.get())
                        || !level.getBiome(feet).is(SpdBiomes.CYST_HIGHLANDS)
                        || level.hasNearbyAlivePlayer(feet.getX(), feet.getY(), feet.getZ(), 28)
                        || (i > 0 && Math.abs(feet.getY() - team.getFirst().getY()) > 3)) return List.of();
            }
            if (!level.getBlockState(feet.below()).isSolidRender(level, feet.below())
                    || !level.getFluidState(feet).isEmpty()) return List.of();
            SoldierEntity soldier = Spd.SOLDIER.get().create(level);
            if (soldier == null) return List.of();
            float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
            soldier.moveTo(feet.getX() + .5, feet.getY(), feet.getZ() + .5, yaw, 0);
            soldier.setYBodyRot(yaw);
            soldier.setYHeadRot(yaw);
            if (!level.noCollision(soldier.getBoundingBox())) return List.of();
            team.add(soldier);
            soldier.joinPatrol(team.getFirst(), i, dir);
        }
        return team;
    }

    private void encounter(ServerLevel level, BlockPos center) {
        if (visited.contains(center.asLong())) return;
        List<SoldierEntity> west = prepare(level, center.offset(-29, 0, 4), new Vec3(0, 0, 1), false);
        List<SoldierEntity> east = prepare(level, center.offset(29, 0, -4), new Vec3(0, 0, -1), false);
        if (west.isEmpty() || east.isEmpty()) return;
        visited.add(center.asLong());
        setDirty();
        ambush(level, west, 1);
        ambush(level, east, -1);
    }

    private static void ambush(ServerLevel level, List<SoldierEntity> team, int side) {
        for (int index = 0; index < team.size(); index++) {
            SoldierEntity soldier = team.get(index);
            level.addFreshEntity(soldier);
            SpiritEntity spirit = Spd.SPIRIT.get().create(level);
            if (spirit == null) continue;
            spirit.moveTo(soldier.getX() + side * (7 + index % 3 * 2), soldier.getY() + 1.5 + index % 3,
                    soldier.getZ() + (index % 2 == 0 ? 2 : -2), side * 90, 0);
            spirit.assault(soldier, 12 + index * 9);
            level.addFreshEntity(spirit);
        }
    }
}
