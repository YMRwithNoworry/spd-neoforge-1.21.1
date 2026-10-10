package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.TickEvent.ServerTickEvent;

/**
 * 怨缠藤野外生成率的开发期自检。传了系统属性 spd.vine.selfTest=true 才会执行。
 *
 * <p>要回答的问题只有一个，但它没法靠读 JSON 回答：怨林里到底有没有长出怨缠藤。</p>
 *
 * <p>做法分两步：①用 BiomeSource#findBiomeHorizontal 找最近的怨林（这条路只采样噪声、不生成区块，
 * 与 /locate biome 是同一套）；②在找到的位置加载 3×3 区块逐格统计，并核对每一根的落点是不是合法支撑
 * （脚下是 spd:infected_terrain 或另一根藤）——后者能挡住"特征挂上了，但藤一放下就自己消失"这种最隐蔽的失败。</p>
 *
 * <p>跑法：./gradlew.bat runServer -PvineSelfTest -PserverPort=&lt;端口&gt; -PspdWorld=&lt;存档名&gt;</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class VineWorldGenSelfTest {

    /** 开关：只有显式传 -Dspd.vine.selfTest=true 才跑。 */
    public static final String PROPERTY = "spd.vine.selfTest";

    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty(PROPERTY, "false"));

    /** 找怨林的搜索半径与步长（与 /locate biome 同一量级）。 */
    private static final int SEARCH_RADIUS = 6400;
    private static final int SEARCH_INCREMENT = 32;
    /** 统计范围：找到的点周围 3×3 区块。 */
    private static final int CHUNK_RADIUS = 1;
    /** 竖直扫描范围：地表上下各若干格（藤是立着长的，只扫地表附近就够）。 */
    private static final int SCAN_BELOW = 8;
    private static final int SCAN_ABOVE = 20;
    /** 超过这个 tick 数还没结论就判失败（找群系 + 生成 9 个区块本该在几秒内完成）。 */
    private static final int BUDGET_TICKS = 1200;

    private static final TagKey<Block> INFECTED_TERRAIN =
            BlockTags.create(new ResourceLocation(Spd.MOD_ID, "infected_terrain"));

    private static boolean started;
    private static boolean ran;
    private static int waited;

    private VineWorldGenSelfTest() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        if (!ENABLED) {
            return;
        }
        MinecraftForge.EVENT_BUS.addListener(VineWorldGenSelfTest::onServerStarted);
        MinecraftForge.EVENT_BUS.addListener(VineWorldGenSelfTest::onServerTick);
        Spd.LOGGER.info("[藤蔓自检] 已开启，服务端启动后开跑");
    }

    private static void onServerStarted(ServerStartedEvent event) {
        started = true;
    }

    private static void onServerTick(ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (!started || ran) {
            return;
        }
        if (++waited < 100) {
            return;
        }
        if (waited > BUDGET_TICKS) {
            ran = true;
            Spd.LOGGER.error("[藤蔓自检] FAIL 超过 {} tick 还没出结论", BUDGET_TICKS);
            return;
        }
        ran = true;
        MinecraftServer server = event.getServer();
        try {
            run(server);
        } catch (Throwable throwable) {
            Spd.LOGGER.error("[藤蔓自检] 异常", throwable);
            Spd.LOGGER.error("[藤蔓自检] FAIL 自检抛异常：{}", throwable);
        }
    }

    private static void run(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level == null) {
            Spd.LOGGER.error("[藤蔓自检] FAIL 拿不到主世界");
            return;
        }
        BlockPos origin = level.getSharedSpawnPos();
        BlockPos center = findGrove(level, origin);
        if (center == null) {
            Spd.LOGGER.error("[藤蔓自检] FAIL {} 格内找不到怨林群系", SEARCH_RADIUS);
            return;
        }
        Spd.LOGGER.info("[藤蔓自检] 最近的怨林在 {}（离出生点约 {} 格），开始统计 {}x{} 区块",
                center, (int) Math.sqrt(center.distSqr(origin)), CHUNK_RADIUS * 2 + 1, CHUNK_RADIUS * 2 + 1);

        int chunkX = center.getX() >> 4;
        int chunkZ = center.getZ() >> 4;
        int vines = 0;
        int unsupported = 0;
        int otherPlants = 0;
        int chunksWithVines = 0;
        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                level.setChunkForced(chunkX + dx, chunkZ + dz, true);
            }
        }
        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                int cx = chunkX + dx;
                int cz = chunkZ + dz;
                int inChunk = 0;
                for (int x = cx << 4; x < (cx << 4) + 16; x++) {
                    for (int z = cz << 4; z < (cz << 4) + 16; z++) {
                        int surface = level
                                .getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z))
                                .getY();
                        for (int y = surface - SCAN_BELOW; y <= surface + SCAN_ABOVE; y++) {
                            BlockPos pos = new BlockPos(x, y, z);
                            var state = level.getBlockState(pos);
                            if (state.is(Spd.GRUDGE_ENTANGLING_VINE.get())) {
                                vines++;
                                inChunk++;
                                var below = level.getBlockState(pos.below());
                                if (!below.is(INFECTED_TERRAIN)
                                        && !below.is(Spd.GRUDGE_ENTANGLING_VINE.get())) {
                                    if (unsupported < 5) {
                                        int nearbyVines = 0;
                                        int nearbyBricks = 0;
                                        for (BlockPos near : BlockPos.betweenClosed(
                                                pos.offset(-4, -2, -4), pos.offset(4, 2, 4))) {
                                            var nearState = level.getBlockState(near);
                                            if (nearState.is(Spd.GRUDGE_ENTANGLING_VINE.get())) {
                                                nearbyVines++;
                                            } else if (nearState.is(Spd.GRUDGE_SHRINE_BRICKS.get())) {
                                                nearbyBricks++;
                                            }
                                        }
                                        int columnSurface = level
                                                .getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos)
                                                .getY();
                                        Spd.LOGGER.error(
                                                "[藤蔓自检] 落点可疑：{} 脚下 {}；地表 y={}（这一格在其上 {} 格）；周围 9x9x5 内藤 {} 根 / 神殿砖 {} 块",
                                                pos,
                                                below.getBlock(),
                                                columnSurface,
                                                pos.getY() - columnSurface,
                                                nearbyVines,
                                                nearbyBricks);
                                    }
                                    unsupported++;
                                }
                            } else if (state.is(Spd.GRUDGE_THORNS.get())
                                    || state.is(Spd.GRUDGE_SHORT_GRASS.get())
                                    || state.is(Spd.GRUDGE_FINE_GRASS.get())) {
                                otherPlants++;
                            }
                        }
                    }
                }
                if (inChunk > 0) {
                    chunksWithVines++;
                }
                Spd.LOGGER.info("[藤蔓自检] 区块 ({}, {})：怨缠藤 {} 根", cx, cz, inChunk);
            }
        }

        boolean ok = vines > 0 && unsupported == 0;
        Spd.LOGGER.info(
                "[藤蔓自检] {} 共 {} 根怨缠藤分布在 {} / {} 个区块里，同范围其它模组植物 {} 块，非法落点 {} 处",
                ok ? "PASS" : "FAIL",
                vines,
                chunksWithVines,
                (CHUNK_RADIUS * 2 + 1) * (CHUNK_RADIUS * 2 + 1),
                otherPlants,
                unsupported);
        Spd.LOGGER.info("[藤蔓自检] 结束（对照：加这个特征之前，怨缠藤只由神殿补丁生成，野外为 0）");
    }

    /** 找最近的怨林：只采样噪声，不生成区块。 */
    private static BlockPos findGrove(ServerLevel level, BlockPos origin) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        BiomeSource source = generator.getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        Pair<BlockPos, Holder<Biome>> found = source.findBiomeHorizontal(
                origin.getX(),
                origin.getY(),
                origin.getZ(),
                SEARCH_RADIUS,
                SEARCH_INCREMENT,
                holder -> holder.is(SpdBiomes.GRUDGE_GROVE),
                level.random,
                true,
                sampler);
        return found == null ? null : found.getFirst();
    }
}
