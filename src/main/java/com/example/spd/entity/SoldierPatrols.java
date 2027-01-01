package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.worldgen.SpdBiomes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
    private enum Formation { WILD, ARENA, EGG, COMPACT }

    private static final ResourceLocation ARENA = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "ruined_arena");
    private final Set<Long> visited = new HashSet<>();

    private final Map<UUID, Long> guards = new HashMap<>();
    private final Set<Long> pending = new HashSet<>();

    private static SoldierPatrols get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(SoldierPatrols::new, SoldierPatrols::load), "spd_arena_patrols");
    }

    static void killed(ServerLevel level, UUID id) {
        if (level.dimension() != Level.OVERWORLD) return;
        var data = get(level);
        Long key = data.guards.remove(id);
        if (key == null) return;
        data.setDirty();
        if (!data.guards.containsValue(key)) data.pending.add(key);
    }

    // 死亡回调只排队。等中央区块加载后再生成，避免实体列表迭代期间修改或强加载远处区块。
    @SubscribeEvent
    public static void awaken(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 10 != 0 || level.getDifficulty() == Difficulty.PEACEFUL) return;
        var data = get(level);
        var it = data.pending.iterator();
        while (it.hasNext()) {
            BlockPos center = BlockPos.of(it.next());
            if (!level.isPositionEntityTicking(center)) continue;
            var boss = Spd.FORGING_GAZE.get().create(level);
            if (boss == null) continue;
            boss.moveTo(Vec3.atBottomCenterOf(center));
            boss.emerge();
            if (level.addFreshEntity(boss)) {
                it.remove();
                data.setDirty();
            }
        }
    }

    private static SoldierPatrols load(CompoundTag tag, HolderLookup.Provider provider) {
        SoldierPatrols data = new SoldierPatrols();
        for (long key : tag.getLongArray("Visited")) data.visited.add(key);
        for (long key : tag.getLongArray("Pending")) data.pending.add(key);
        for (Tag entry : tag.getList("Guards", Tag.TAG_COMPOUND)) {
            CompoundTag guard = (CompoundTag) entry;
            data.guards.put(guard.getUUID("Id"), guard.getLong("Center"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putLongArray("Visited", visited.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("Pending", pending.stream().mapToLong(Long::longValue).toArray());
        ListTag list = new ListTag();
        guards.forEach((id, key) -> {
            CompoundTag guard = new CompoundTag();
            guard.putUUID("Id", id);
            guard.putLong("Center", key);
            list.add(guard);
        });
        tag.put("Guards", list);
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
                var data = get(level);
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
            List<SoldierEntity> patrol = prepare(level, anchor, dir, Formation.WILD);
            if (addTeam(level, patrol)) return;
        }
    }

    public static boolean spawnFromEgg(ServerLevel level, BlockPos anchor, Direction facing) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        for (var formation : List.of(Formation.EGG, Formation.COMPACT)) {
            for (int turn = 0; turn < 4; turn++) {
                var team = prepare(level, anchor, Vec3.atLowerCornerOf(facing.getNormal()), formation);
                if (!team.isEmpty()) {
                    team.forEach(SoldierEntity::setPersistenceRequired);
                    return addTeam(level, team);
                }
                facing = facing.getClockWise();
            }
        }
        return false;
    }

    private static boolean addTeam(ServerLevel level, List<SoldierEntity> team) {
        if (team.isEmpty()) return false;
        for (int i = 0; i < team.size(); i++) {
            if (!level.addFreshEntity(team.get(i))) {
                team.subList(0, i).forEach(SoldierEntity::discard);
                return false;
            }
        }
        return true;
    }

    // 先确认完整队形的每一个落脚点，防止在悬崖两侧或水里刷出半支队伍。
    private static List<SoldierEntity> prepare(ServerLevel level, BlockPos anchor, Vec3 dir, Formation formation) {
        List<SoldierEntity> team = new ArrayList<>(8);
        for (int i = 0; i < 8; i++) {
            Vec3 offset = SoldierEntity.offset(i, dir, formation == Formation.COMPACT);
            BlockPos feet = anchor.offset((int) Math.round(offset.x), 0, (int) Math.round(offset.z));
            if (!level.hasChunkAt(feet)) return List.of();
            if (formation == Formation.WILD) {
                feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet);
                if (!level.getBlockState(feet.below()).is(Spd.CYST.get())
                        || !level.getBiome(feet).is(SpdBiomes.CYST_HIGHLANDS)
                        || level.hasNearbyAlivePlayer(feet.getX(), feet.getY(), feet.getZ(), 28)
                        || (i > 0 && Math.abs(feet.getY() - team.getFirst().getY()) > 3)) return List.of();
            }
            if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                    || !level.getFluidState(feet).isEmpty()) return List.of();
            SoldierEntity soldier = Spd.SOLDIER.get().create(level);
            if (soldier == null) return List.of();
            float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
            soldier.moveTo(feet.getX() + .5, feet.getY(), feet.getZ() + .5, yaw, 0);
            soldier.setYBodyRot(yaw);
            soldier.setYHeadRot(yaw);
            soldier.joinPatrol(i == 0 ? soldier : team.getFirst(), i, dir);
            if (!level.noCollision(soldier.getBoundingBox())) return List.of();
            team.add(soldier);
        }
        return team;
    }

    private void encounter(ServerLevel level, BlockPos center) {
        if (visited.contains(center.asLong())) return;
        List<SoldierEntity> west = prepare(level, center.offset(-29, 0, 4), new Vec3(0, 0, 1), Formation.ARENA);
        List<SoldierEntity> east = prepare(level, center.offset(29, 0, -4), new Vec3(0, 0, -1), Formation.ARENA);
        if (west.isEmpty() || east.isEmpty()) return;
        List<SoldierEntity> added = new ArrayList<>(16);
        for (var team : List.of(west, east)) {
            for (var soldier : team) {
                soldier.setPersistenceRequired();
                if (!level.addFreshEntity(soldier)) {
                    added.forEach(SoldierEntity::discard);
                    return;
                }
                added.add(soldier);
            }
        }
        visited.add(center.asLong());
        for (var soldier : added) guards.put(soldier.getUUID(), center.asLong());
        setDirty();
        ambush(level, west, 1);
        ambush(level, east, -1);
    }

    private static void ambush(ServerLevel level, List<SoldierEntity> team, int side) {
        for (int index = 0; index < team.size(); index++) {
            SoldierEntity soldier = team.get(index);
            SpiritEntity spirit = Spd.SPIRIT.get().create(level);
            if (spirit == null) continue;
            spirit.moveTo(soldier.getX() + side * (7 + index % 3 * 2), soldier.getY() + 1.5 + index % 3,
                    soldier.getZ() + (index % 2 == 0 ? 2 : -2), side * 90, 0);
            spirit.assault(soldier, 12 + index * 9);
            level.addFreshEntity(spirit);
        }
    }
}
