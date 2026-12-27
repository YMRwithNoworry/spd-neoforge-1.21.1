package com.example.spd.weather;

import com.example.spd.Spd;
import com.example.spd.block.GrudgeEntanglingVineBlock;
import com.example.spd.worldgen.SpdBiomes;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 血雨下的「疯长」：只作用于<b>感染地形</b>里的模组植物，尤其是怨缠藤。
 *
 * <p>为什么不做成"给所有植物加速随机刻"：原版的随机刻是按区块随机挑位置的，模组的植物只占其中
 * 极小一部分，靠它根本看不出"疯长"。这里反过来做 —— 在玩家周围<b>主动采样</b>，采到感染地形上的
 * 模组植物就直接催它一下，命中率可控、开销也可控（每个玩家每秒 26 次采样，全局每次最多 20 个动作）。</p>
 *
 * <p>三种催法，对应三种植物的真实生长方式：</p>
 * <ol>
 *   <li><b>怨缠藤</b>：它的生长本来就是"排一个 30 秒的方块刻往上长一格"（见
 *       {@code GrudgeEntanglingVineBlock}）。血雨里把这一 tick 重排成 1～3 tick，于是肉眼可见地
 *       窜上去；顺带按概率在旁边能站住的地方再冒一根新藤。</li>
 *   <li><b>感染草</b>：直接调它自己的 {@code randomTick} —— 那套逻辑本来就会把怨恨土吃成草，
 *       血雨里等于把"感染在扩散"这个观感放大。</li>
 *   <li><b>其它模组植物</b>（细怨草 / 短怨草 / 怨棘 / 怨痕）：调一次随机刻，并按概率在附近
 *       能存活的位置扩散一株。</li>
 * </ol>
 *
 * <p><b>"感染地形"的判定</b>：脚下是 {@code spd:infected_terrain} 里的方块，或者身处模组的感染群系。
 * 用方块而不是只看群系，是为了让玩家自己铺的感染地（以及神殿、怨渊海床）同样算数 —— 也让自检
 * 能在任何地方搭一块感染地来验证这条规则。</p>
 */
public final class BloodRainGrowth {

    /** 结算间隔（tick）：每秒一次。 */
    private static final int INTERVAL_TICKS = 20;
    /** 每个玩家每次采样多少格。 */
    private static final int SAMPLES_PER_PLAYER = 26;
    /** 每次结算全局最多做多少个"催长"动作（采样不计入）。 */
    private static final int MAX_ACTIONS_PER_INTERVAL = 20;
    /** 采样半径（格）。 */
    private static final int RADIUS = 24;
    /** 采样垂直半径（格）。 */
    private static final int VERTICAL_RADIUS = 8;
    /** 藤蔓旁边再冒一根新藤的概率。 */
    private static final float VINE_SPROUT_CHANCE = 0.35F;
    /** 其它植物扩散一株的概率。 */
    private static final float PLANT_SPREAD_CHANCE = 0.25F;

    private static final TagKey<Block> INFECTED_TERRAIN =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "infected_terrain"));

    /** 会被血雨催长的模组植物（延迟初始化：方块注册完成之后才能取）。 */
    @Nullable
    private static Set<Block> plants;

    /** 累计催长次数（诊断与自检用）。 */
    private static int actions;

    private BloodRainGrowth() {
    }

    /** 累计催长动作数。 */
    public static int totalActions() {
        return actions;
    }

    /** 每次血雨开始时清零，便于自检按"这一场"来判定。 */
    public static void resetCounter() {
        actions = 0;
    }

    /** 下界 / 末地不长感染植物，只在主世界生效。 */
    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level == null || level.getGameTime() % INTERVAL_TICKS != 0) {
            return;
        }
        int budget = MAX_ACTIONS_PER_INTERVAL;
        RandomSource random = level.random;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() != level) {
                continue;
            }
            BlockPos center = player.blockPosition();
            for (int i = 0; i < SAMPLES_PER_PLAYER && budget > 0; i++) {
                BlockPos pos = center.offset(
                        random.nextInt(RADIUS * 2 + 1) - RADIUS,
                        random.nextInt(VERTICAL_RADIUS * 2 + 1) - VERTICAL_RADIUS,
                        random.nextInt(RADIUS * 2 + 1) - RADIUS);
                if (growAt(level, pos, random)) {
                    budget--;
                }
            }
        }
    }

    /**
     * 是不是"感染地形"：脚下是感染方块，或身处模组的感染群系。
     *
     * <p>形参是 {@link LevelReader} 而不是 {@code Level}，是为了让刷卡阶段的 {@code ServerLevelAccessor}
     * 也能复用 —— SPD 怪物的生成判据（{@code SpdSpawnRules}）要问同一个问题：这里算不算感染地。</p>
     */
    public static boolean isInfectedTerrain(LevelReader level, BlockPos pos) {
        if (level.getBlockState(pos.below()).is(INFECTED_TERRAIN)) {
            return true;
        }
        return level.getBiome(pos).is(SpdBiomes.GRUDGE_GROVE)
                || level.getBiome(pos).is(SpdBiomes.ABYSSAL_GRUDGE_SEA)
                || level.getBiome(pos).is(SpdBiomes.GRUDGE_CINDER_WASTE)
                || level.getBiome(pos).is(SpdBiomes.BLOODMARROW_MIRE)
                || level.getBiome(pos).is(SpdBiomes.INVERSE_GRUDGE_RIFT)
                || level.getBiome(pos).is(SpdBiomes.CYST_HIGHLANDS);
    }

    /**
     * 在一格上催一次长。
     *
     * <p>公开是给开发期自检用的：专用服务器上没有玩家，采样循环（围绕玩家取样）跑不出任何东西，
     * 自检需要能<b>直接</b>对某个位置催一次，才能验证"感染地形才催、藤蔓催得最快"这两条规则本身。
     * 采样循环与这里共用同一套判定，所以规则改动不会只改到一边。</p>
     *
     * @return 是否真的做了动作（采样循环据此扣预算）
     */
    public static boolean growAt(ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isLoaded(pos) || !isInfectedTerrain(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();

        if (block == Spd.GRUDGE_ENTANGLING_VINE.get()) {
            // 直接调它自己的生长实现，而不是重排方块刻：原版的方块刻调度对同一格会去重，
            // 血雨里排 6 次只长了 1 格（自检实测），根本"疯"不起来。
            // 只有一列的最上面那节能长，所以先爬到顶再调。
            BlockPos top = pos;
            for (int i = 0; i < 24 && level.getBlockState(top.above()).is(block); i++) {
                top = top.above();
            }
            GrudgeEntanglingVineBlock.growOne(level, top);
            actions++;
            if (random.nextFloat() < VINE_SPROUT_CHANCE) {
                sproutVine(level, pos, random);
            }
            return true;
        }

        if (block == Spd.HATEFUL_GRASS_BLOCK.get()) {
            // 感染草自己的随机刻会把附近的怨恨土吃成草 —— 血雨里让这一步跑得更勤。
            state.randomTick(level, pos, random);
            actions++;
            return true;
        }

        if (plants().contains(block)) {
            state.randomTick(level, pos, random);
            actions++;
            if (random.nextFloat() < PLANT_SPREAD_CHANCE) {
                spread(level, pos, state, random);
            }
            return true;
        }
        return false;
    }

    /** 在附近能站稳的感染地面上再长一根怨缠藤。 */
    private static void sproutVine(ServerLevel level, BlockPos origin, RandomSource random) {
        BlockState vine = Spd.GRUDGE_ENTANGLING_VINE.get().defaultBlockState();
        for (int attempt = 0; attempt < 4; attempt++) {
            BlockPos target = origin.offset(
                    random.nextInt(7) - 3, random.nextInt(3) - 1, random.nextInt(7) - 3);
            if (!level.isLoaded(target) || !level.isEmptyBlock(target)) {
                continue;
            }
            if (!isInfectedTerrain(level, target) || !vine.canSurvive(level, target)) {
                continue;
            }
            level.setBlockAndUpdate(target, vine);
            return;
        }
    }

    /** 把一株植物往旁边挪一格长出去（同一套"能不能站稳"的判定）。 */
    private static void spread(ServerLevel level, BlockPos origin, BlockState state, RandomSource random) {
        for (int attempt = 0; attempt < 4; attempt++) {
            BlockPos target = origin.offset(
                    random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
            if (!level.isLoaded(target) || !level.isEmptyBlock(target)) {
                continue;
            }
            if (!isInfectedTerrain(level, target) || !state.canSurvive(level, target)) {
                continue;
            }
            level.setBlockAndUpdate(target, state);
            return;
        }
    }

    private static Set<Block> plants() {
        Set<Block> cached = plants;
        if (cached == null) {
            cached = Set.of(
                    Spd.GRUDGE_FINE_GRASS.get(),
                    Spd.GRUDGE_SHORT_GRASS.get(),
                    Spd.GRUDGE_THORNS.get(),
                    Spd.GRUDGE_STIGMA.get(),
                    Spd.GRIEVETANGLE_KELP.get(),
                    Spd.GRIEVETANGLE_KELP_PLANT.get());
            plants = cached;
        }
        return cached;
    }
}
