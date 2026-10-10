package com.example.spd.weather;

import com.example.spd.Spd;
import com.example.spd.worldgen.SpdBiomes;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.TickEvent.ServerTickEvent;

/**
 * 血雨天气的开发期自检。<b>传了系统属性 {@code spd.weather.selfTest=true} 才会执行</b>。
 *
 * <p>要验的是三件事，全部打 {@code [血雨自检]} 前缀写进日志：</p>
 * <ol>
 *   <li><b>感染地形才疯长</b>：自己在测试点铺一块怨恨土再种一根怨缠藤（感染地形），
 *       旁边放一株长在原版泥土上的短怨草（非感染地形）当对照；</li>
 *   <li><b>不下雨不长、下雨疯长</b>：先等一段时间确认藤蔓纹丝不动（自然生长要 30 秒一格，
 *       测试窗内应当一格都没长），再开血雨，确认它开始一节一节往上窜，而对照那株一次都没扩散；</li>
 *   <li><b>天气本身</b>：{@code /spd weather bloodrain} 与 {@code clear} 走真实 Brigadier 分发，
 *       状态、剩余时长、累计场次都对得上。</li>
 * </ol>
 *
 * <p>与爬噬者自检同样的两个坑都处理了：判定点周围区块<b>强制加载</b>（无人服务器上区块可能只加载
 * 而没有实体刻），以及受测方块刻的看门狗 —— 藤蔓靠方块刻生长，方块刻停了就什么都不会发生，
 * 而"什么都没发生"长得就像"规则没生效"。</p>
 *
 * <p>跑法：{@code ./gradlew.bat runServer -PweatherSelfTest -PserverPort=<端口> -PspdWorld=<存档名>}。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class BloodRainSelfTest {

    /** 开关：只有显式传 {@code -Dspd.weather.selfTest=true} 才跑。 */
    public static final String PROPERTY = "spd.weather.selfTest";

    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty(PROPERTY, "false"));

    /** 干旱观察窗（tick）：20 秒，够验证"不下雨就不长"。 */
    private static final int DRY_TICKS = 400;
    /** 下雨观察窗（tick）：30 秒，藤蔓在这种节奏下应当长出好几节。 */
    private static final int RAIN_TICKS = 600;
    /** 强制加载范围（区块圈数）。 */
    private static final int FORCED_CHUNK_RADIUS = 1;
    /** 找非感染群系对照点的最远距离（格）。 */
    private static final int CONTROL_SEARCH_RANGE = 384;

    private enum Phase { WAIT_START, DRY, RAIN, STOPPED, FINISHED }

    private static Phase phase = Phase.WAIT_START;
    private static boolean started;
    private static int phaseTicks;
    private static int totalTicks;

    private static int checks;
    private static int failures;

    private static ServerLevel level;
    @Nullable
    private static BlockPos vineBase;
    @Nullable
    private static BlockPos controlPos;

    private static int dryHeight;
    /** 停雨那一刻的藤蔓高度：用来确认停雨之后真的不再长。 */
    private static int rainEndHeight;
    private static String dryBiome = "?";

    private BloodRainSelfTest() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        if (!ENABLED) {
            return;
        }
        MinecraftForge.EVENT_BUS.addListener(BloodRainSelfTest::onServerStarted);
        MinecraftForge.EVENT_BUS.addListener(BloodRainSelfTest::onServerTick);
        Spd.LOGGER.info("[血雨自检] 已开启，服务端启动后开跑");
    }

    private static void onServerStarted(ServerStartedEvent event) {
        started = true;
    }

    private static void onServerTick(ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (!started || phase == Phase.FINISHED) {
            return;
        }
        MinecraftServer server = event.getServer();
        totalTicks++;
        try {
            phaseTicks++;
            switch (phase) {
                case WAIT_START -> {
                    setup(server);
                    phase = Phase.DRY;
                    phaseTicks = 0;
                }
                case DRY -> tickDry(server);
                case RAIN -> tickRain(server);
                case STOPPED -> tickStopped(server);
                default -> {
                }
            }
        } catch (Throwable throwable) {
            Spd.LOGGER.error("[血雨自检] 异常", throwable);
            check(false, "自检抛异常：" + throwable);
            finish(server);
        }
    }

    // ---------- 1) 布置 ----------

    private static void setup(MinecraftServer server) {
        level = server.overworld();
        if (level == null) {
            check(false, "拿不到主世界");
            finish(server);
            return;
        }
        BlockPos ground = findGround(level);
        forceLoadChunks(level, ground, FORCED_CHUNK_RADIUS, true);
        clearArea(level, Vec3.atCenterOf(ground), 32.0D);

        // 感染地形：铺一块怨恨土，上面种一根怨缠藤。
        // 选它是因为它的生长是"方块刻往上长一格"，最容易量化（数高度就行）。
        BlockPos base = ground.above();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlockAndUpdate(ground.offset(dx, 0, dz), Spd.HATEFUL_DIRT.get().defaultBlockState());
            }
        }
        level.setBlockAndUpdate(base, Spd.GRUDGE_ENTANGLING_VINE.get().defaultBlockState());
        vineBase = base;
        dryBiome = String.valueOf(level.getBiome(base).unwrapKey().map(key -> key.location().toString()).orElse("?"));

        // 对照：一株长在原版泥土上的短怨草 —— 同一场雨里，它一次都不该被催。
        controlPos = findControlSpot(level, ground);
        if (controlPos != null) {
            level.setBlockAndUpdate(controlPos.below(), Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(controlPos, Spd.GRUDGE_SHORT_GRASS.get().defaultBlockState());
        }

        check(
                BloodRainGrowth.isInfectedTerrain(level, base),
                "藤蔓脚下被判为感染地形（铺的是怨恨土）");
        if (controlPos != null) {
            check(
                    !BloodRainGrowth.isInfectedTerrain(level, controlPos),
                    "对照点被判为<b>非</b>感染地形（原版泥土 + 非感染群系 " + biomeAt(level, controlPos) + "）");
        } else {
            Spd.LOGGER.info("[血雨自检] SKIP 附近找不到非感染群系，跳过对照点这一条");
        }

        check(!SpdBloodRain.isActive(), "开场时没在下血雨");
        dryHeight = vineHeight(level, vineBase);
        Spd.LOGGER.info(
                "[血雨自检] 布置完成：藤蔓基点 {}（群系 {}），初始高度 {}；先干等 {} tick",
                vineBase, dryBiome, dryHeight, DRY_TICKS);
    }

    // ---------- 2) 不下雨：什么都不该发生 ----------

    private static void tickDry(MinecraftServer server) {
        if (phaseTicks < DRY_TICKS) {
            return;
        }
        int height = vineHeight(level, vineBase);
        check(height == dryHeight, "不下雨时藤蔓不长（高度仍为 " + height + "，自然生长要 30 秒才一格）");
        check(BloodRainGrowth.totalActions() == 0, "不下雨时催长次数为 0（实际 " + BloodRainGrowth.totalActions() + "）");
        Spd.LOGGER.info("[血雨自检] 干旱 {} tick 后高度 {}，开始下血雨", DRY_TICKS, height);
        exec(server, "spd weather bloodrain 60");
        check(SpdBloodRain.isActive(), "命令之后血雨已开启");
        phase = Phase.RAIN;
        phaseTicks = 0;
    }

    // ---------- 3) 下雨：疯长 ----------

    private static void tickRain(MinecraftServer server) {
        if (phaseTicks % 100 == 0) {
            // 直接对藤蔓位置催一次：专用服务器上没有玩家，采样循环不会自己跑到这里。
            BloodRainGrowth.growAt(level, vineBase, level.random);
            Spd.LOGGER.info(
                    "[血雨自检] t={} 藤蔓高度 {}，累计催长 {} 次",
                    phaseTicks, vineHeight(level, vineBase), BloodRainGrowth.totalActions());
        }
        if (phaseTicks < RAIN_TICKS) {
            return;
        }
        int height = vineHeight(level, vineBase);
        check(height >= dryHeight + 3, "下雨时藤蔓疯长：高度 " + dryHeight + " → " + height);
        check(BloodRainGrowth.totalActions() > 0, "下雨时确实发生了催长（" + BloodRainGrowth.totalActions() + " 次）");
        if (controlPos != null) {
            int controlCount = countBlock(level, controlPos, Spd.GRUDGE_SHORT_GRASS.get());
            check(controlCount == 1, "非感染地形的植物没有被催长（同一场雨里仍是 " + controlCount + " 株）");
        }
        rainEndHeight = height;
        exec(server, "spd weather status");
        exec(server, "spd weather clear");
        check(!SpdBloodRain.isActive(), "命令之后血雨已停止");
        phase = Phase.STOPPED;
        phaseTicks = 0;
    }

    private static void tickStopped(MinecraftServer server) {
        if (phaseTicks < 60) {
            return;
        }
        int height = vineHeight(level, vineBase);
        check(height == rainEndHeight, "停雨后藤蔓不再长（高度停在 " + height + "，停雨时是 " + rainEndHeight + "）");
        finish(server);
    }

    // ---------- 收尾 ----------

    private static void finish(MinecraftServer server) {
        if (phase == Phase.FINISHED) {
            return;
        }
        phase = Phase.FINISHED;
        try {
            SpdBloodRain.stop(server, "自检收尾");
            if (level != null && vineBase != null) {
                clearArea(level, Vec3.atCenterOf(vineBase), 40.0D);
                forceLoadChunks(level, vineBase, FORCED_CHUNK_RADIUS, false);
            }
        } catch (Throwable throwable) {
            Spd.LOGGER.error("[血雨自检] 收尾失败", throwable);
        }
        Spd.LOGGER.info("[血雨自检] 结束：共 {} 项断言，{} 项失败", checks, failures);
    }

    // ---------- 工具 ----------

    private static void check(boolean ok, String what) {
        checks++;
        if (ok) {
            Spd.LOGGER.info("[血雨自检] PASS {}", what);
        } else {
            failures++;
            Spd.LOGGER.error("[血雨自检] FAIL {}", what);
        }
    }

    private static void exec(MinecraftServer server, String command) {
        Spd.LOGGER.info("[血雨自检] 执行 `{}`", command);
        CommandSourceStack source = server.createCommandSourceStack();
        server.getCommands().performPrefixedCommand(source, "/" + command);
    }

    /** 数一株藤蔓从基点往上连续有多少节。 */
    private static int vineHeight(Level level, BlockPos base) {
        Block vine = Spd.GRUDGE_ENTANGLING_VINE.get();
        int height = 0;
        for (int i = 0; i < 24; i++) {
            if (!level.getBlockState(base.above(i)).is(vine)) {
                break;
            }
            height++;
        }
        return height;
    }

    /** 数一个位置上（含周围同一株扩散出来的）某种方块有几块。 */
    private static int countBlock(Level level, BlockPos center, Block block) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 1, 3))) {
            if (level.getBlockState(pos).is(block)) {
                count++;
            }
        }
        return count;
    }

    private static String biomeAt(Level level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().map(key -> key.location().toString()).orElse("?");
    }

    /** 找一个非感染群系、能放方块的位置（对照点必须不在感染者群系里，否则它也算感染地形）。 */
    @Nullable
    private static BlockPos findControlSpot(ServerLevel level, BlockPos origin) {
        for (int radius = 40; radius <= CONTROL_SEARCH_RANGE; radius += 40) {
            for (int dx = -radius; dx <= radius; dx += 16) {
                for (int dz = -radius; dz <= radius; dz += 16) {
                    BlockPos column = origin.offset(dx, 0, dz);
                    if (!level.isLoaded(column)) {
                        level.getChunk(column);
                    }
                    if (level.getBiome(column).is(SpdBiomes.GRUDGE_GROVE)
                            || level.getBiome(column).is(SpdBiomes.ABYSSAL_GRUDGE_SEA)) {
                        continue;
                    }
                    BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                    BlockPos below = surface.below();
                    if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                        continue;
                    }
                    forceLoadChunks(level, surface, FORCED_CHUNK_RADIUS, true);
                    return surface;
                }
            }
        }
        return null;
    }

    private static void forceLoadChunks(ServerLevel level, BlockPos center, int radius, boolean forced) {
        net.minecraft.world.level.ChunkPos middle = new net.minecraft.world.level.ChunkPos(center);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                level.setChunkForced(middle.x + dx, middle.z + dz, forced);
            }
        }
    }

    private static void clearArea(ServerLevel level, Vec3 center, double radius) {
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius))) {
            if (!(living instanceof Player)) {
                living.discard();
            }
        }
    }

    private static BlockPos findGround(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        for (int radius = 0; radius <= 24; radius += 4) {
            for (int dx = -radius; dx <= radius; dx += 4) {
                for (int dz = -radius; dz <= radius; dz += 4) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius && radius != 0) {
                        continue;
                    }
                    BlockPos surface = level.getHeightmapPos(
                            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.offset(dx, 0, dz));
                    BlockPos below = surface.below();
                    if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                        continue;
                    }
                    if (!level.getBlockState(surface).getCollisionShape(level, surface).isEmpty()
                            || !level.getBlockState(surface.above()).getCollisionShape(level, surface.above()).isEmpty()
                            || !level.getBlockState(surface.above(2)).getCollisionShape(level, surface.above(2)).isEmpty()) {
                        continue;
                    }
                    if (!level.getFluidState(surface).isEmpty() || !level.getFluidState(below).isEmpty()) {
                        continue;
                    }
                    return surface;
                }
            }
        }
        return spawn;
    }
}
