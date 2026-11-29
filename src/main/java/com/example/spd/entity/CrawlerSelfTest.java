package com.example.spd.entity;

import com.example.spd.Spd;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in server-side behavior checks for the Grudge Remains Crawler. */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class CrawlerSelfTest {
    public static final String PROPERTY = "spd.crawler.selfTest";

    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty(PROPERTY, "false"));
    private static final String TAG = "spd_crawler_selftest";
    private static final int FLEE_TICKS = 160;
    private static final int FUSION_BUDGET_TICKS = 800;
    private static final int EVOLUTION_BUDGET_TICKS = 800;
    private static final int TOTAL_BUDGET_TICKS = 2400;
    private static final double TEST_AREA_RADIUS = 40.0D;
    private static final double NEAR_RADIUS = 8.0D;
    private static final float INITIAL_SCALE = 0.70F;

    private enum Phase {
        WAIT_START,
        SETUP,
        FLEE,
        FUSION,
        EVOLUTION,
        FINISHED
    }

    private static Phase phase = Phase.WAIT_START;
    private static boolean started;
    private static int phaseTicks;
    private static int totalTicks;
    private static int checks;
    private static int failures;
    private static boolean spawnRuleWasOn;
    private static ServerLevel level;
    private static Vec3 spot = Vec3.ZERO;
    private static Vec3 crawlerStart = Vec3.ZERO;
    private static Vec3 threatStart = Vec3.ZERO;
    private static int targetTicks;
    private static long fusionStartedAt = -1L;
    private static double fusionInitialDistance;
    private static boolean fusionApproachObserved;
    private static boolean fusionPairObserved;

    @Nullable
    private static GrudgeRemainsCrawlerEntity crawler;
    @Nullable
    private static Mob threat;
    @Nullable
    private static GrudgeRemainsCrawlerEntity fusionFirst;
    @Nullable
    private static GrudgeRemainsCrawlerEntity fusionSecond;

    private CrawlerSelfTest() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        if (!ENABLED) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(CrawlerSelfTest::onServerStarted);
        NeoForge.EVENT_BUS.addListener(CrawlerSelfTest::onServerTick);
        Spd.LOGGER.info("[爬噬自检] 已开启，服务端启动后开跑");
    }

    private static void onServerStarted(ServerStartedEvent event) {
        started = true;
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (!started || phase == Phase.FINISHED) {
            return;
        }

        MinecraftServer server = event.getServer();
        totalTicks++;
        if (totalTicks > TOTAL_BUDGET_TICKS) {
            check(false, "自检超过总时长预算，当前阶段 " + phase);
            finish(server);
            return;
        }

        try {
            phaseTicks++;
            switch (phase) {
                case WAIT_START -> advance(server, Phase.SETUP);
                case FLEE -> tickFlee(server);
                case FUSION -> tickFusion(server);
                case EVOLUTION -> tickEvolution(server);
                default -> {
                }
            }
        } catch (Throwable throwable) {
            Spd.LOGGER.error("[爬噬自检] 行为自检执行失败", throwable);
            check(false, "自检抛出异常：" + throwable);
            finish(server);
        }
    }

    private static void advance(MinecraftServer server, Phase next) {
        phase = next;
        phaseTicks = 0;
        switch (next) {
            case SETUP -> enterSetup(server);
            case FLEE -> enterFlee();
            case FUSION -> enterFusion();
            case EVOLUTION -> enterEvolution();
            default -> {
            }
        }
    }

    private static void enterSetup(MinecraftServer server) {
        level = server.overworld();
        if (level == null) {
            check(false, "无法取得主世界");
            finish(server);
            return;
        }

        spawnRuleWasOn = level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).get();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        spot = findGround(level);
        forceLoadChunks(level, spot, 1, true);
        clearArea(level, spot, TEST_AREA_RADIUS);

        crawler = spawnCrawler(level, spot, 0, false);
        if (crawler == null) {
            check(false, "爬噬者创建失败");
            finish(server);
            return;
        }

        check(crawler.getMaxHealth() == 2.0F && crawler.getHealth() == 2.0F,
                "初始生命值与生命上限均为 2");
        check(crawler.getGestation() == 0, "新生个体孕育值为 0");

        LivingEntity dummy = EntityType.COW.create(level);
        if (dummy == null) {
            check(false, "无法创建无害的攻击测试目标");
            finish(server);
            return;
        }
        float targetHealth = dummy.getHealth();
        boolean attacked = crawler.doHurtTarget(dummy);
        check(!attacked && dummy.getHealth() == targetHealth, "普通攻击不会造成伤害");
        dummy.discard();

        threat = spawn(level, EntityType.ZOMBIE, spot.add(3.5D, 0.0D, 0.0D), true);
        if (threat == null) {
            check(false, "无法创建逃跑测试用僵尸");
            finish(server);
            return;
        }
        advance(server, Phase.FLEE);
    }

    private static void enterFlee() {
        crawlerStart = crawler.position();
        threatStart = threat.position();
        targetTicks = 0;
        log("开始检查爬噬者是否会主动远离敌对生物");
    }

    private static void tickFlee(MinecraftServer server) {
        if (crawler == null || threat == null || crawler.isRemoved() || threat.isRemoved()) {
            check(false, "逃跑测试实体提前消失：爬噬者 removed="
                    + (crawler == null || crawler.isRemoved()) + "，威胁 removed="
                    + (threat == null || threat.isRemoved()));
            finish(server);
            return;
        }
        if (crawler.getTarget() != null && crawler.getTarget().isAlive()) {
            targetTicks++;
        }
        if (phaseTicks < FLEE_TICKS) {
            return;
        }

        double moved = horizontal(crawlerStart, crawler.position());
        double before = horizontal(crawlerStart, threatStart);
        double after = horizontal(crawler.position(), threat.position());
        check(targetTicks == 0, "逃跑时没有锁定或攻击目标");
        check(moved >= 4.0D && after > before, "主动远离僵尸：位移 " + number(moved)
                + " 格，间距从 " + number(before) + " 增至 " + number(after) + " 格");

        remove(crawler);
        remove(threat);
        crawler = null;
        threat = null;
        advance(server, Phase.FUSION);
    }

    private static void enterFusion() {
        fusionFirst = spawnCrawler(level, spot.add(-4.0D, 0.0D, 0.0D), 0, false);
        fusionSecond = spawnCrawler(level, spot.add(4.0D, 0.0D, 0.0D), 0, false);
        fusionStartedAt = -1L;
        fusionApproachObserved = false;
        fusionPairObserved = false;
        if (fusionFirst == null || fusionSecond == null) {
            check(false, "融合测试实体创建失败");
            finish(server());
            return;
        }
        fusionInitialDistance = horizontal(fusionFirst.position(), fusionSecond.position());
        check(fusionFirst.getGestation() == 0 && fusionSecond.getGestation() == 0,
                "融合前双方孕育值均为 0");
        log("等待相距 {} 格的两只零孕育值个体主动靠近并融合", number(fusionInitialDistance));
    }

    private static void tickFusion(MinecraftServer server) {
        List<GrudgeRemainsCrawlerEntity> nearby = crawlersNear();
        if (fusionFirst == null || fusionSecond == null) {
            check(false, "融合测试实体引用丢失");
            finish(server);
            return;
        }

        if (!fusionPairObserved && fusionFirst.isAlive() && fusionSecond.isAlive()
                && fusionFirst.isFusing() && fusionSecond.isFusing()) {
            fusionPairObserved = true;
            check(true, "双方同步进入融合状态");
        }
        if (fusionFirst.isAlive() && fusionSecond.isAlive()
                && fusionFirst.isFusionTimerRunning() && fusionSecond.isFusionTimerRunning()
                && fusionStartedAt < 0L) {
            fusionStartedAt = level.getGameTime();
            check(true, "双方靠近后开始 100 tick 融合计时");
        }
        if (!fusionApproachObserved && fusionFirst.isAlive() && fusionSecond.isAlive()) {
            double distance = horizontal(fusionFirst.position(), fusionSecond.position());
            if (distance < fusionInitialDistance - 0.5D) {
                fusionApproachObserved = true;
                check(true, "融合过程中双方主动缩短距离至 " + number(distance) + " 格");
            }
        }

        boolean firstAlive = fusionFirst.isAlive();
        boolean secondAlive = fusionSecond.isAlive();
        if (firstAlive != secondAlive) {
            GrudgeRemainsCrawlerEntity survivor = firstAlive ? fusionFirst : fusionSecond;
            long fusionDuration = fusionStartedAt < 0L ? -1L : level.getGameTime() - fusionStartedAt;
            check(fusionPairObserved, "完成融合前双方曾同步进入融合状态");
            check(fusionStartedAt >= 0L, "双方靠近后启动了融合计时");
            check(fusionApproachObserved, "融合期间双方确实靠近");
            check(fusionDuration >= GrudgeRemainsCrawlerEntity.FUSION_DURATION_TICKS
                            && fusionDuration <= GrudgeRemainsCrawlerEntity.FUSION_DURATION_TICKS + 1L,
                    "融合持续 " + fusionDuration + " tick，目标为 "
                            + GrudgeRemainsCrawlerEntity.FUSION_DURATION_TICKS + " tick");
            check(survivor.getGestation() == 1, "融合后存活者孕育值增加 1");
            check(survivor.getScale() > INITIAL_SCALE, "融合后存活者体型变大");
            check(survivor.isAlive(), "融合后存活者仍然存活");
            survivor.discard();
            fusionFirst = null;
            fusionSecond = null;
            advance(server, Phase.EVOLUTION);
            return;
        }
        if ((!firstAlive && !secondAlive) || phaseTicks > FUSION_BUDGET_TICKS) {
            double remainingDistance = fusionFirst.isAlive() && fusionSecond.isAlive()
                    ? horizontal(fusionFirst.position(), fusionSecond.position())
                    : -1.0D;
            check(false, "融合超时或两只测试实体均消失，附近剩余 " + nearby.size()
                    + " 只，配对间距 " + number(remainingDistance) + " 格");
            finish(server);
        }
    }

    private static void enterEvolution() {
        GrudgeRemainsCrawlerEntity ready = spawnCrawler(level, spot.add(-0.7D, 0.0D, 0.0D), 2, false);
        GrudgeRemainsCrawlerEntity partner = spawnCrawler(level, spot.add(0.7D, 0.0D, 0.0D), 0, false);
        if (ready == null || partner == null) {
            check(false, "进化测试实体创建失败");
            finish(server());
            return;
        }
        check(ready.getGestation() == 2 && partner.getGestation() == 0,
                "进化验证从孕育值 2 与 0 的融合开始");
    }

    private static void tickEvolution(MinecraftServer server) {
        List<EntityType<? extends Mob>> pool = GrudgeRemainsCrawlerEntity.evolutionTypes();
        List<Mob> evolved = level.getEntitiesOfClass(
                Mob.class,
                box(spot, NEAR_RADIUS),
                mob -> pool.contains(mob.getType()));
        if (!evolved.isEmpty()) {
            List<GrudgeRemainsCrawlerEntity> remaining = crawlersNear();
            check(remaining.isEmpty(), "孕育值达到 3 后爬噬者消失");
            check(pool.contains(evolved.get(0).getType()), "孕育值达到 3 后生成进化池中的目标");
            log("生成进化目标 {}", typeKey(evolved.get(0).getType()));
            finish(server);
            return;
        }
        if (phaseTicks > EVOLUTION_BUDGET_TICKS) {
            List<GrudgeRemainsCrawlerEntity> remaining = crawlersNear();
            check(false, "孕育值达到 3 后未在预算内生成进化目标，剩余爬噬者 " + remaining.size() + " 只");
            finish(server);
        }
    }

    private static void finish(MinecraftServer server) {
        if (phase == Phase.FINISHED) {
            return;
        }
        phase = Phase.FINISHED;
        try {
            if (level != null) {
                clearArea(level, spot, TEST_AREA_RADIUS);
                forceLoadChunks(level, spot, 1, false);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(spawnRuleWasOn, server);
                server.saveEverything(true, true, true);
            }
        } catch (Throwable throwable) {
            Spd.LOGGER.error("[爬噬自检] 收尾失败", throwable);
        }
        Spd.LOGGER.info("[爬噬自检] 结束：共 {} 项断言，{} 项失败", checks, failures);
    }

    private static <T extends Mob> T spawn(
            ServerLevel level, EntityType<T> type, Vec3 pos, boolean freeze) {
        T mob = type.create(level);
        if (mob == null) {
            return null;
        }
        mob.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        mob.setPersistenceRequired();
        mob.setInvulnerable(true);
        mob.addTag(TAG);
        if (freeze) {
            mob.setNoAi(true);
        }
        return level.addFreshEntity(mob) ? mob : null;
    }

    @Nullable
    private static GrudgeRemainsCrawlerEntity spawnCrawler(
            ServerLevel level, Vec3 pos, int gestation, boolean freeze) {
        GrudgeRemainsCrawlerEntity entity = Spd.GRUDGE_REMAINS_CRAWLER.get().create(level);
        if (entity == null) {
            return null;
        }
        entity.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        entity.setGestation(gestation);
        entity.setPersistenceRequired();
        entity.setInvulnerable(true);
        entity.addTag(TAG);
        if (freeze) {
            entity.setNoAi(true);
        }
        return level.addFreshEntity(entity) ? entity : null;
    }

    private static List<GrudgeRemainsCrawlerEntity> crawlersNear() {
        return level.getEntitiesOfClass(
                GrudgeRemainsCrawlerEntity.class,
                box(spot, NEAR_RADIUS));
    }

    private static void clearArea(ServerLevel level, Vec3 center, double radius) {
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, box(center, radius))) {
            if (!(living instanceof Player)) {
                living.discard();
            }
        }
    }

    private static void remove(@Nullable LivingEntity entity) {
        if (entity != null) {
            entity.discard();
        }
    }

    private static void forceLoadChunks(ServerLevel level, Vec3 center, int radius, boolean forced) {
        ChunkPos middle = new ChunkPos(BlockPos.containing(center));
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                level.setChunkForced(middle.x + dx, middle.z + dz, forced);
            }
        }
    }

    private static Vec3 findGround(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        for (int radius = 0; radius <= 24; radius += 4) {
            for (int dx = -radius; dx <= radius; dx += 4) {
                for (int dz = -radius; dz <= radius; dz += 4) {
                    if (radius != 0 && Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    BlockPos surface = level.getHeightmapPos(
                            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.offset(dx, 0, dz));
                    BlockPos below = surface.below();
                    if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                        continue;
                    }
                    if (!level.getBlockState(surface).getCollisionShape(level, surface).isEmpty()
                            || !level.getBlockState(surface.above()).getCollisionShape(level, surface.above()).isEmpty()) {
                        continue;
                    }
                    if (!level.getFluidState(surface).isEmpty() || !level.getFluidState(below).isEmpty()) {
                        continue;
                    }
                    return new Vec3(surface.getX() + 0.5D, surface.getY(), surface.getZ() + 0.5D);
                }
            }
        }
        return Vec3.atBottomCenterOf(spawn);
    }

    private static AABB box(Vec3 center, double radius) {
        return new AABB(center, center).inflate(radius);
    }

    private static double horizontal(Vec3 first, Vec3 second) {
        double dx = first.x - second.x;
        double dz = first.z - second.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String typeKey(EntityType<?> type) {
        return String.valueOf(EntityType.getKey(type));
    }

    private static MinecraftServer server() {
        if (level == null || level.getServer() == null) {
            throw new IllegalStateException("主世界没有服务器");
        }
        return level.getServer();
    }

    private static void check(boolean passed, String message) {
        checks++;
        if (passed) {
            Spd.LOGGER.info("[爬噬自检] PASS {}", message);
        } else {
            failures++;
            Spd.LOGGER.error("[爬噬自检] FAIL {}", message);
        }
    }

    private static void log(String message, Object... args) {
        Spd.LOGGER.info("[爬噬自检] " + message, args);
    }
}
