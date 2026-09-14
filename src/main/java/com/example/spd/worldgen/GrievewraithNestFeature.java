package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * 怨骸末影巢穴：一座由怨祠砖砌成的骨质塔楼。
 *
 * <p>塔身底面 5x5，向上收分成 3x3 与塔顶十字，通高 9~14 格。内部中空，足以容纳数只怨骸末影
 * （怨骸末影）与中央的宝箱；底层留有一个两层高的门洞。塔身以怨祠砖为主，混以怨渊板岩、蚀岩
 * 残块与孕怨蚀岩作为「骨缝」装饰。</p>
 *
 * <p>与沉没的怨祠不同，本结构只建在地表：如果落点在水下、悬空或者世界高度不够，会立刻放弃，
 * 避免生成半截塔楼。怨骸末影在生成期直接放置（{@code level.addFreshEntity}），这是相对
 * 「玩家靠近后伏击」的简化方案。</p>
 */
public class GrievewraithNestFeature extends Feature<NoneFeatureConfiguration> {

    /** 底座半径：2 → 5x5 底面。 */
    private static final int BASE_RADIUS = 2;
    /** 塔身总高（含地板层）：9 ~ 14 格。 */
    private static final int MIN_HEIGHT = 9;
    private static final int HEIGHT_SPAN = 6;
    /** 塔内生成的怨骸末影数量：2 ~ 4。 */
    private static final int MIN_WRAITHS = 2;
    private static final int WRAITH_SPAN = 3;

    /** 中央宝箱的战利品表。 */
    private static final ResourceKey<LootTable> NEST_LOOT_TABLE = ResourceKey.create(
            Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "chests/grievewraith_nest"));

    public GrievewraithNestFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        int height = MIN_HEIGHT + random.nextInt(HEIGHT_SPAN);

        // 海洋 / 深水上方直接放弃：否则下面的 cursor 会一路穿水扫到海床，再在第 92 行的
        // 三项检查里因为 base 是水而失败——这里先用一次读取省掉整段无意义的下探。
        if (level.getBlockState(origin).is(Blocks.WATER) || level.getBlockState(origin.below()).is(Blocks.WATER)) {
            return false;
        }

        // placed_feature 用 heightmap 放置 origin（通常就在地表上方），向下找到第一块实心地面。
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(
                origin.getX(),
                Math.min(origin.getY() + 1, level.getMaxBuildHeight() - 1),
                origin.getZ());
        while (cursor.getY() > level.getMinBuildHeight() && !level.getBlockState(cursor).isSolid()) {
            cursor.move(Direction.DOWN);
        }
        if (!level.getBlockState(cursor).isSolid()) {
            return false; // 一路掉到世界底部都没有地面：虚空柱，直接放弃。
        }
        BlockPos ground = cursor.immutable();
        BlockPos base = ground.above();

        // 廉价的三项检查：地面结实、落点不在水下、整座塔不超出世界高度。
        if (!level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
            return false;
        }
        // heightmap 会忽略树叶，落点有可能正好是树顶；树干/树叶不算地基。
        BlockState groundState = level.getBlockState(ground);
        if (groundState.is(BlockTags.LOGS) || groundState.is(BlockTags.LEAVES)) {
            return false;
        }
        if (base.getY() + height + 1 > level.getMaxBuildHeight()) {
            return false;
        }
        for (int dy = 0; dy < 3; dy++) {
            if (level.getBlockState(base.above(dy)).is(Blocks.WATER)) {
                return false;
            }
        }

        BlockState brick = Spd.GRUDGE_SHRINE_BRICKS.get().defaultBlockState();
        BlockState deepslate = Spd.GRUDGE_ABYSSAL_DEEPSLATE.get().defaultBlockState();
        BlockState rock = Spd.GRUDGE_ERODED_ROCK.get().defaultBlockState();
        BlockState cyst = Spd.CYST.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        int shaftTop = height - 4; // 最后一层 5x5 塔身
        int ringTop = height - 2;  // 最后一层 3x3 收分
        int cap = height - 1;      // 塔顶十字/顶盖

        int placed = 0;

        // 地基：填平缓坡上的缝隙，避免塔身悬空。
        for (int dx = -BASE_RADIUS; dx <= BASE_RADIUS; dx++) {
            for (int dz = -BASE_RADIUS; dz <= BASE_RADIUS; dz++) {
                level.setBlock(base.offset(dx, -1, dz), deepslate, 2);
                placed++;
            }
        }

        // 地板：外圈怨祠砖，中心 3x3 用怨渊板岩。
        for (int dx = -BASE_RADIUS; dx <= BASE_RADIUS; dx++) {
            for (int dz = -BASE_RADIUS; dz <= BASE_RADIUS; dz++) {
                boolean inner = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                level.setBlock(base.offset(dx, 0, dz), inner ? deepslate : brick, 2);
                placed++;
            }
        }

        Direction door = Direction.Plane.HORIZONTAL.getRandomDirection(random);

        // 塔身：1 .. height-1
        for (int y = 1; y < height; y++) {
            int extent = y <= shaftTop ? BASE_RADIUS : (y <= ringTop ? 1 : 0);
            if (extent == 0) {
                // 塔顶：中心一枚孕怨蚀岩，四臂怨祠砖，四角骨刺。
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        boolean centre = dx == 0 && dz == 0;
                        boolean corner = dx != 0 && dz != 0;
                        level.setBlock(base.offset(dx, y, dz), centre || corner ? cyst : brick, 2);
                        placed++;
                    }
                }
                continue;
            }
            for (int dx = -extent; dx <= extent; dx++) {
                for (int dz = -extent; dz <= extent; dz++) {
                    BlockPos pos = base.offset(dx, y, dz);
                    boolean onWall = Math.abs(dx) == extent || Math.abs(dz) == extent;
                    if (!onWall) {
                        // 中空：只在真的有东西时写一次，平地塔通常完全不写。
                        if (!level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, air, 2);
                            placed++;
                        }
                        continue;
                    }
                    if (extent == BASE_RADIUS && y <= 2
                            && dx == door.getStepX() * BASE_RADIUS
                            && dz == door.getStepZ() * BASE_RADIUS) {
                        // 两层高的门洞，玩家与怨骸末影都能进出。
                        level.setBlock(pos, air, 2);
                        placed++;
                        continue;
                    }
                    level.setBlock(pos, wallMaterial(brick, rock, cyst, dx, y, dz), 2);
                    placed++;
                }
            }
        }

        // 塔内的骨质节点（四角），与中央宝箱错开一格。
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                level.setBlock(base.offset(sx, 1, sz), cyst, 2);
                placed++;
            }
        }

        // 中央奖励：宝箱挂在 spd:chests/grievewraith_nest 战利品表上。
        BlockPos chestPos = base.above(1);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, door.getOpposite()), 2);
        placed++;
        if (level.getBlockEntity(chestPos) instanceof RandomizableContainerBlockEntity chest) {
            chest.setLootTable(NEST_LOOT_TABLE, random.nextLong());
        }

        // 生成期直接放置怨骸末影（2~4 只），放在地板上互不重叠的四格。
        // 实体类型由并行的实体工作流注册在 Spd.GRIEVEWRAITH；这里直接引用，缺失即编译失败。
        EntityType<?> wraith = Spd.GRIEVEWRAITH.get();
        BlockPos[] slots = {
            base.offset(1, 1, 0),
            base.offset(-1, 1, 0),
            base.offset(0, 1, 1),
            base.offset(0, 1, -1)
        };
        int count = MIN_WRAITHS + random.nextInt(WRAITH_SPAN);
        int start = random.nextInt(slots.length);
        for (int i = 0; i < count && i < slots.length; i++) {
            spawnWraith(level, wraith, slots[(start + i) % slots.length], random);
        }

        return placed > 0;
    }

    /**
     * 塔身用料：以怨祠砖为主，掺入蚀岩残块与孕怨蚀岩；每逢三层的四向中点嵌一条孕怨蚀岩「骨缝」。
     */
    private static BlockState wallMaterial(BlockState brick, BlockState rock, BlockState cyst, int dx, int y, int dz) {
        if (y % 3 == 0 && (dx == 0 || dz == 0)) {
            return cyst;
        }
        int hash = Math.floorMod(dx * 11 + dz * 7 + y * 5, 9);
        if (hash == 0) {
            return rock;
        }
        if (hash <= 2) {
            return cyst;
        }
        return brick;
    }

    private static void spawnWraith(WorldGenLevel level, EntityType<?> type, BlockPos pos, RandomSource random) {
        Entity entity = type.create(level.getLevel());
        if (entity == null) {
            return;
        }
        entity.moveTo(pos, random.nextFloat() * 360.0F, 0.0F);
        if (entity instanceof Mob mob) {
            // 结构生物不参与自然消失，否则玩家靠近前巢穴就空了。
            mob.setPersistenceRequired();
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
        }
        level.addFreshEntity(entity);
    }
}
