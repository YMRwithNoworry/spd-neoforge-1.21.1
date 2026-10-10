package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultyState;
import com.example.spd.entity.ai.SpdPrey;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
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
 * 怨骸爬噬者的开发期行为自检。<b>传了系统属性 {@code spd.crawler.selfTest=true} 才会执行</b>，
 * 平时这个类里没有任何代码会被调用（与 {@code SpdDifficultySelfTest} 一个套路）。
 *
 * <p>为什么需要它：这只生物的规则全是<b>时间 + 随机</b>驱动的 —— 融合每 40 tick 掷一次概率、进化要等
 * 30 tick 前摇、逃跑要看 10 tick 一次且相位错开的实体查询。这些都无法靠读代码或跑一次构建确认，
 * 只能真的把服务端跑起来、让实体自己 tick 出来看。四条规则各验一段，全部打 {@code [爬噬自检]} 前缀写
 * 进日志：</p>
 *
 * <ol>
 *   <li><b>不主动攻击 + 躲避模组外生物</b>：旁边放一头牛（冻结，保证参照点不动），跑 140 tick，看它
 *       是否既不设目标、不咬牛，又真的朝反方向跑开；</li>
 *   <li><b>只躲模组外的</b>：换成一只同命名空间的感染生物（模组僵尸，冻结），同样跑 140 tick，
 *       它应当完全不逃 —— 证明判定走的是命名空间而不是"见到活物就跑"；</li>
 *   <li><b>融合不看体型、每次融合都变大</b>：放一只一阶 + 一只二阶（都冻结，位置固定），等它们融合，
 *       断言结果的阶数与体型都大于两者（一阶 + 二阶 → 三阶）；</li>
 *   <li><b>融合满次数后随机进化</b>：接着把这只的融合次数推到当前难度要求的次数（自检把难度设成
 *       普通档 = 3 次，与需求里的"融合 3 次"一致），断言它进入进化前摇、随后被换成一:<b>进化池里</b>
 *       的某一只高级感染生物。</li>
 * </ol>
 *
 * <p>为了不让随机与地形干扰结论，自检做了三件事：临时关掉自然生成（避免野生怪混进"附近有几只"的
 * 计数）、把区域内原有生物清空、并把需要静止的实体 {@code setNoAi(true)} 钉在原地（融合判定写在
 * {@code tick()} 里，不受 {@code noAi} 影响，因此冻住不影响被测规则）。</p>
 *
 * <p>跑法：{@code ./gradlew.bat runServer -PcrawlerSelfTest -PserverPort=<端口> -PspdWorld=<存档名>}。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class CrawlerSelfTest {

    /** 开关：只有显式传 {@code -Dspd.crawler.selfTest=true} 才跑。 */
    public static final String PROPERTY = "spd.crawler.selfTest";

    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty(PROPERTY, "false"));

    /** 自检实体的标记：结束时按它清场。 */
    private static final String TAG = "spd_crawler_selftest";

    /**
     * 自检跑的难度档。
     *
     * <p>普通档 = 融合 3 次进化、融合概率 30%，正好对应需求里的"融合 3 次过后进化"；同时也说明这条
     * 阈值是<b>按难度</b>取的（其它档位是 5 / 4 / 2 / 1 次）。</p>
     */
    private static final SpdDifficulty TEST_DIFFICULTY = SpdDifficulty.NORMAL;

    private static final int FLEE_TICKS = 140;
    private static final int IGNORE_KIN_TICKS = 140;
    private static final int FUSION_PAIR_BUDGET_TICKS = 1600;
    private static final int FUSION_CHAIN_BUDGET_TICKS = 2600;
    private static final int EVOLVE_BUDGET_TICKS = 240;
    private static final int TOTAL_BUDGET_TICKS = 8000;

    /** 融合判定半径（实体自身的判定是 2.5 格，这里放宽一点用来找"场上还剩几只"）。 */
    private static final double NEAR_RADIUS = 6.0D;

    /** 自检阶段。 */
    private enum Phase {
        WAIT_START,
        SETUP,
        FLEE,
        IGNORE_KIN,
        FUSION_PAIR,
        FUSION_CHAIN,
        EVOLVE_WAIT,
        FINISHED
    }

    private static Phase phase = Phase.WAIT_START;
    private static boolean started;
    private static int phaseTicks;
    private static int totalTicks;

    private static int checks;
    private static int failures;

    private static ServerLevel level;
    private static Vec3 spot = Vec3.ZERO;

    private static boolean spawnRuleWasOn;
    private static SpdDifficulty startupDifficulty;

    /** 当前受测的爬噬者（融合会把旧个体换成新的，所以这个引用会更新）。 */
    @Nullable
    private static GrudgeRemainsCrawlerEntity crawler;

    @Nullable
    private static LivingEntity threat;

    private static Vec3 crawlerStart = Vec3.ZERO;
    private static Vec3 threatStart = Vec3.ZERO;

    /** 逃跑段里"它有目标"的 tick 数：全程必须是 0。 */
    private static int targetTicks;

    /**
     * 第一次发现"爬噬者已经不在场上了"的 phaseTicks —— 也就是新生个体落地的那一 tick。
     *
     * <p>负值表示还没观察到。进化会把爬噬者本体换成新生个体，两者不存在于同一 tick，所以这个读数
     * 是"新生个体已经活了多久"的<b>上界</b>；拿它去断言新生加成的剩余时长，才不会把"自检自己晚了几
     * 十 tick 才来查"当成"效果时长不对"。</p>
     */
    private static int evolvedBornPhaseTicks = -1;

    /** 「实体到底有没有在被 tick」的看门狗：上一次取样的总 tick 与受测实体的 tickCount。 */
    private static int guardAtTotalTicks;
    private static int guardAtEntityTicks = -1;

    private CrawlerSelfTest() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        if (!ENABLED) {
            return;
        }
        MinecraftForge.EVENT_BUS.addListener(CrawlerSelfTest::onServerStarted);
        MinecraftForge.EVENT_BUS.addListener(CrawlerSelfTest::onServerTick);
        Spd.LOGGER.info("[爬噬自检] 已开启，服务端启动后开跑");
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
        if (totalTicks > TOTAL_BUDGET_TICKS) {
            check(false, "自检超过总时长预算 " + TOTAL_BUDGET_TICKS + " tick（卡在 " + phase + "）");
            finish(server);
            return;
        }
        try {
            phaseTicks++;
            switch (phase) {
                case WAIT_START -> advance(server, Phase.SETUP);
                case FLEE -> tickFlee();
                case IGNORE_KIN -> tickIgnoreKin();
                case FUSION_PAIR -> tickFusionPair(server);
                case FUSION_CHAIN -> tickFusionChain(server);
                case EVOLVE_WAIT -> tickEvolveWait(server);
                default -> {
                }
            }
        } catch (Throwable throwable) {
            Spd.LOGGER.error("[爬噬自检] 异常", throwable);
            check(false, "自检抛异常：" + throwable);
            finish(server);
        }
    }

    // ---------- 阶段推进 ----------

    private static void advance(MinecraftServer server, Phase next) {
        if (phase == Phase.FINISHED) {
            return;
        }
        phase = next;
        phaseTicks = 0;
        switch (next) {
            case SETUP -> enterSetup(server);
            case FLEE -> enterFlee();
            case IGNORE_KIN -> enterIgnoreKin();
            case FUSION_PAIR -> enterFusionPair();
            case EVOLVE_WAIT -> log(
                    "第 {} 次融合完成，本体进入进化前摇", TEST_DIFFICULTY.crawlerFusionsToEvolve());
            default -> {
            }
        }
    }

    // ---------- 1) 准备 ----------

    private static void enterSetup(MinecraftServer server) {
        level = server.overworld();
        if (level == null) {
            check(false, "拿不到主世界");
            finish(server);
            return;
        }
        // 关掉自然生成：不然"附近有几只爬噬者"会被野生的混淆，融合链也会被打断。
        spawnRuleWasOn = level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).get();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        startupDifficulty = SpdDifficultyState.current();
        SpdDifficultyState.set(level, TEST_DIFFICULTY);

        spot = findGround(level);
        // 关键：没有玩家在线时，出生点附近那几个区块可能只"加载"而没有"实体刻"
        // （实测实体 tickCount 涨到 19 就停住），那样实体根本不 tick，融合自然永远不会发生。
        // 给判定点周围 3×3 区块加强制加载票据，保证整段自检里实体真的在被 tick。
        forceLoadChunks(level, spot, 1, true);
        clearArea(level, spot, 32.0D);
        log(
                "开始自检：判定点 {}，难度临时设为 {}（融合 {} 次进化、融合概率 {}%）",
                format(spot),
                TEST_DIFFICULTY.chineseName(),
                TEST_DIFFICULTY.crawlerFusionsToEvolve(),
                Math.round(TEST_DIFFICULTY.crawlerFusionChance() * 100.0F));
        advance(server, Phase.FLEE);
    }

    // ---------- 2) 不主动攻击 + 躲避模组外生物 ----------

    private static void enterFlee() {
        crawler = spawnCrawler(level, spot, 1, false);
        // 牛是"模组外活体"的代表，冻结它保证参照点不移动（牛会自己乱走，测距离就不准了）。
        threat = spawn(level, EntityType.COW, spot.add(3.0D, 0.0D, 0.0D), true);
        if (crawler == null || threat == null) {
            check(false, "实体创建失败（爬噬者 " + (crawler != null) + "，牛 " + (threat != null) + "）");
            return;
        }
        crawlerStart = crawler.position();
        threatStart = threat.position();
        targetTicks = 0;
        resetTickGuard();
        log("① 不主动攻击 / 躲避模组外生物：爬噬者 vs 牛（距离 3 格），观察 {} tick", FLEE_TICKS);
    }

    private static void tickFlee() {
        if (crawler == null || threat == null) {
            return;
        }
        if (crawler.getTarget() != null) {
            targetTicks++;
        }
        if (phaseTicks < FLEE_TICKS) {
            return;
        }
        double moved = horizontal(crawler.position(), crawlerStart);
        double before = horizontal(crawlerStart, threatStart);
        double now = horizontal(crawler.position(), threat.position());
        check(
                crawler.tickCount >= FLEE_TICKS - 10,
                "受测实体真的在被 tick（观察 " + FLEE_TICKS + " tick，它自己走了 " + crawler.tickCount + " tick）");
        check(targetTicks == 0, "没被激怒时从不设定攻击目标（有目标的 tick 数 = " + targetTicks + "）");
        check(
                crawler.getLastHurtByMob() == null,
                "全程没有攻击过任何东西（最后攻击者 = " + crawler.getLastHurtByMob() + "）");
        check(
                threat.getHealth() == threat.getMaxHealth(),
                "没有咬旁边的牛（牛血量 " + threat.getHealth() + "/" + threat.getMaxHealth() + "）");
        check(moved >= 4.0D, "主动逃开：位移 " + number(moved) + " 格");
        check(now > before, "逃的方向是远离：与牛的距离 " + number(before) + " → " + number(now) + " 格");
        remove(crawler);
        remove(threat);
        crawler = null;
        threat = null;
        advance(server(), Phase.IGNORE_KIN);
    }

    // ---------- 3) 只躲模组外的生物 ----------

    private static void enterIgnoreKin() {
        crawler = spawnCrawler(level, spot, 1, false);
        // 同命名空间的感染生物：冻结它，否则它会自己走开、也会去打别的东西。
        threat = spawn(level, Spd.MOLD_ZOMBIE.get(), spot.add(3.0D, 0.0D, 0.0D), true);
        if (crawler == null || threat == null) {
            check(false, "实体创建失败（爬噬者 " + (crawler != null) + "，模组僵尸 " + (threat != null) + "）");
            return;
        }
        crawlerStart = crawler.position();
        threatStart = threat.position();
        targetTicks = 0;
        resetTickGuard();
        check(
                !SpdPrey.isForeignLivingEntity(threat),
                "同命名空间的生物不算「模组外活体」（判定入口 SpdPrey.isForeignLivingEntity = false）");
        log("② 只躲模组外的：爬噬者 vs 模组僵尸（同为 spd 命名空间），观察 {} tick", IGNORE_KIN_TICKS);
    }

    private static void tickIgnoreKin() {
        if (crawler == null || threat == null) {
            return;
        }
        if (crawler.getTarget() != null) {
            targetTicks++;
        }
        if (phaseTicks < IGNORE_KIN_TICKS) {
            return;
        }
        double moved = horizontal(crawler.position(), crawlerStart);
        double now = horizontal(crawler.position(), threat.position());
        check(
                crawler.tickCount >= IGNORE_KIN_TICKS - 10,
                "受测实体真的在被 tick（它自己走了 " + crawler.tickCount + " tick）");
        check(moved < 5.0D, "同类在 3 格内也不逃（位移只有 " + number(moved) + " 格，逃跑的话会拉大到 10 格以上）");
        check(now < 8.0D, "始终待在同类身边：距离 " + number(now) + " 格");
        check(targetTicks == 0, "也没有攻击同类（有目标的 tick 数 = " + targetTicks + "）");
        remove(crawler);
        remove(threat);
        crawler = null;
        threat = null;
        advance(server(), Phase.FUSION_PAIR);
    }

    // ---------- 4) 融合不看体型 + 每次融合都变大 ----------

    private static void enterFusionPair() {
        // 两只都冻结：位置固定，才能保证"一阶与二阶确实挨在一起融合了"，而不是各自走开各自没碰面。
        GrudgeRemainsCrawlerEntity tier1 = spawnCrawler(level, spot.add(-0.7D, 0.0D, 0.0D), 1, true);
        GrudgeRemainsCrawlerEntity tier2 = spawnCrawler(level, spot.add(0.7D, 0.0D, 0.0D), 2, true);
        if (tier1 == null || tier2 == null) {
            check(false, "爬噬者创建失败");
            return;
        }
        log(
                "③ 融合不看体型：放一只一阶（体型 {}）与一只二阶（体型 {}），两者相距 1.4 格，等它们融合",
                number(tier1.getScale()),
                number(tier2.getScale()));
        check(tier1.getTier() == 1 && tier2.getTier() == 2, "两只个体的初始阶数不同（1 与 2）");
    }

    private static void tickFusionPair(MinecraftServer server) {
        List<GrudgeRemainsCrawlerEntity> near = crawlersNear();
        if (phaseTicks % 200 == 0 && near.size() == 2) {
            // 诊断：融合一直不发生时要能一眼看出卡在哪一步（实体有没有 tick、距离在不在范围内）。
            GrudgeRemainsCrawlerEntity a = near.get(0);
            GrudgeRemainsCrawlerEntity b = near.get(1);
            log(
                    "诊断 t={}：距离 {}，tickCount {}/{}，fusionCount {}/{}，在融合范围内 {}",
                    phaseTicks,
                    number(a.distanceTo(b)),
                    a.tickCount,
                    b.tickCount,
                    a.getFusionCount(),
                    b.getFusionCount(),
                    a.getBoundingBox().inflate(2.5D).intersects(b.getBoundingBox()));
            if (!guardTicking(server, a)) {
                return;
            }
        }
        if (near.size() == 1) {
            GrudgeRemainsCrawlerEntity fused = near.get(0);
            fused.setNoAi(true);
            check(fused.getFusionCount() == 1, "第一次融合后融合次数 = " + fused.getFusionCount());
            check(
                    fused.getTier() == GrudgeRemainsCrawlerEntity.MAX_TIER,
                    "一阶 + 二阶 融合成功，结果阶数 = " + fused.getTier() + "（＝比两者都高，说明融合不看体型）");
            check(
                    fused.getScale() > 1.15F,
                    "体型比原来的两只都大：" + number(1.15D) + " / " + number(0.85D) + " → " + number(fused.getScale()));
            crawler = fused;
            advance(server, Phase.FUSION_CHAIN);
            return;
        }
        if (phaseTicks > FUSION_PAIR_BUDGET_TICKS) {
            check(false, "等了 " + FUSION_PAIR_BUDGET_TICKS + " tick 也没发生第一次融合（场上还有 " + near.size() + " 只）");
            finish(server);
        }
    }

    // ---------- 5) 融合满次数 → 随机进化 ----------

    private static void tickFusionChain(MinecraftServer server) {
        if (crawler == null || crawler.isRemoved()) {
            List<GrudgeRemainsCrawlerEntity> near = crawlersNear();
            if (near.isEmpty()) {
                check(false, "融合链中断：场上已经没有爬噬者");
                finish(server);
                return;
            }
            crawler = near.get(0);
            crawler.setNoAi(true);
            log(
                    "新的融合体出现：阶数 {}，体型 {}，已融合 {} 次",
                    crawler.getTier(),
                    number(crawler.getScale()),
                    crawler.getFusionCount());
        }

        if (phaseTicks % 200 == 0 && !guardTicking(server, crawler)) {
            return;
        }

        int required = TEST_DIFFICULTY.crawlerFusionsToEvolve();
        if (crawler.getFusionCount() >= required) {
            check(true, "融合满 " + required + " 次（当前 " + crawler.getFusionCount() + " 次）后开始进化");
            check(crawler.isInvulnerable(), "进化前摇期间本体无敌");
            advance(server, Phase.EVOLVE_WAIT);
            return;
        }

        // 伙伴在上一次融合里被消耗掉了，重新放一只一阶的在旁边（冻结 → 位置固定）。
        List<GrudgeRemainsCrawlerEntity> others = crawlersNear();
        others.removeIf(other -> other == crawler);
        if (others.isEmpty()) {
            spawnCrawler(level, crawler.position().add(1.4D, 0.0D, 0.0D), 1, true);
        }

        if (phaseTicks > FUSION_CHAIN_BUDGET_TICKS) {
            check(false, "融合次数卡在 " + crawler.getFusionCount() + " / " + required + "，超时");
            finish(server);
        }
    }

    private static void tickEvolveWait(MinecraftServer server) {
        if (phaseTicks < 60) {
            return;
        }
        if (!crawlersNear().isEmpty()) {
            if (phaseTicks > EVOLVE_BUDGET_TICKS) {
                check(false, "进化前摇结束后爬噬者仍然在场（没被换掉）");
                finish(server);
            }
            return;
        }
        // 爬噬者消失的那一 tick 就是新生个体落地的那一 tick（进化里先 addFreshEntity、紧接着 discard）。
        if (evolvedBornPhaseTicks < 0) {
            evolvedBornPhaseTicks = phaseTicks;
        }
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, box(spot, 10.0D));
        if (mobs.isEmpty()) {
            check(false, "进化后原地没有生成任何生物");
            finish(server);
            return;
        }
        Mob evolved = mobs.get(0);
        List<EntityType<? extends Mob>> pool = GrudgeRemainsCrawlerEntity.evolutionTypes();
        check(
                pool.contains(evolved.getType()),
                "进化成高级感染生物：" + typeKey(evolved.getType()) + "（在进化池的 " + pool.size() + " 种里按权重随机）");
        log("进化池 = " + pool.stream().map(CrawlerSelfTest::typeKey).toList());
        checkNewbornBuffs(evolved);
        finish(server);
    }

    /**
     * 新生个体的加成：30 秒抗性 II + 1 分钟力量 II。
     *
     * <p>时长按"新生个体已经活了最多多久"反推下界：自检晚来几十 tick 不该算失败，但效果时长短了一半
     * （例如常量被改错、或者只挂了一个）必须报出来。</p>
     */
    private static void checkNewbornBuffs(Mob evolved) {
        int sinceBorn = evolvedBornPhaseTicks < 0 ? 0 : phaseTicks - evolvedBornPhaseTicks;
        assertBuff(
                evolved,
                MobEffects.DAMAGE_RESISTANCE,
                "抗性 II",
                GrudgeRemainsCrawlerEntity.EVOLVED_RESISTANCE_TICKS,
                sinceBorn);
        assertBuff(
                evolved,
                MobEffects.DAMAGE_BOOST,
                "力量 II",
                GrudgeRemainsCrawlerEntity.EVOLVED_STRENGTH_TICKS,
                sinceBorn);
    }

    private static void assertBuff(
            Mob evolved, MobEffect effect, String label, int expectedTicks, int sinceBorn) {
        MobEffectInstance instance = evolved.getEffect(effect);
        if (instance == null) {
            check(false, "新生个体身上没有" + label);
            return;
        }
        // 已经过去 sinceBorn ～ sinceBorn+1 tick，剩余时长必须落在 [expected - sinceBorn - 40, expected]。
        int lower = expectedTicks - sinceBorn - 40;
        check(
                instance.getAmplifier() == GrudgeRemainsCrawlerEntity.EVOLVED_BUFF_AMPLIFIER
                        && instance.getDuration() <= expectedTicks
                        && instance.getDuration() >= lower,
                "新生个体带着" + label + "：等级 " + (instance.getAmplifier() + 1) + "、剩余 "
                        + instance.getDuration() + " tick（配置 " + expectedTicks + " tick，出生约 "
                        + sinceBorn + " tick 前）");
    }

    // ---------- 收尾 ----------

    private static void finish(MinecraftServer server) {
        if (phase == Phase.FINISHED) {
            return;
        }
        phase = Phase.FINISHED;
        try {
            if (level != null) {
                clearArea(level, spot, 40.0D);
                forceLoadChunks(level, spot, 1, false);
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(spawnRuleWasOn, server);
                if (startupDifficulty != null) {
                    SpdDifficultyState.set(level, startupDifficulty);
                }
                // 存档数据是懒写的，自检常被外部直接杀进程结束，这里显式存一次。
                server.saveEverything(true, true, true);
            }
        } catch (Throwable throwable) {
            Spd.LOGGER.error("[爬噬自检] 收尾失败", throwable);
        }
        Spd.LOGGER.info(
                "[爬噬自检] 结束：共 {} 项断言，{} 项失败（难度已还原为启动档 {}，自然生成已恢复）",
                checks,
                failures,
                startupDifficulty == null ? "?" : startupDifficulty.chineseName());
    }

    // ---------- 工具 ----------

    private static void check(boolean ok, String what) {
        checks++;
        if (ok) {
            Spd.LOGGER.info("[爬噬自检] PASS {}", what);
        } else {
            failures++;
            Spd.LOGGER.error("[爬噬自检] FAIL {}", what);
        }
    }

    private static void log(String format, Object... args) {
        Spd.LOGGER.info("[爬噬自检] " + format, args);
    }

    private static MinecraftServer server() {
        return level.getServer() == null ? throwNoServer() : level.getServer();
    }

    private static MinecraftServer throwNoServer() {
        throw new IllegalStateException("主世界没有服务器");
    }

    @Nullable
    private static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, Vec3 pos, boolean freeze) {
        T mob = type.create(level);
        if (mob == null) {
            return null;
        }
        mob.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        mob.setPersistenceRequired();
        mob.addTag(TAG);
        if (freeze) {
            mob.setNoAi(true);
        }
        level.addFreshEntity(mob);
        return mob;
    }

    /** 造一只指定阶数的爬噬者；阶数要在入世界之前设好，否则会先按一阶的上限回一次血。 */
    @Nullable
    private static GrudgeRemainsCrawlerEntity spawnCrawler(ServerLevel level, Vec3 pos, int tier, boolean freeze) {
        GrudgeRemainsCrawlerEntity entity = Spd.GRUDGE_REMAINS_CRAWLER.get().create(level);
        if (entity == null) {
            return null;
        }
        entity.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        entity.setTier(tier);
        entity.setPersistenceRequired();
        entity.addTag(TAG);
        if (freeze) {
            entity.setNoAi(true);
        }
        level.addFreshEntity(entity);
        return entity;
    }

    /**
     * 给判定点周围 {@code radius} 圈区块加强制加载票据（{@code /forceload} 的 API 版本）。
     *
     * <p>不加这一道，"实体有没有在被 tick"就取决于有没有玩家在线：实测无人服务器上那几块区块只
     * "加载"而不"实体刻"，实体的 tickCount 会停在 19 不动 —— 那样融合、逃跑、进化全都测不出来，
     * 而且每一条都会<b>假通过</b>（位移 0 格看起来就像"没有逃"）。</p>
     */
    private static void forceLoadChunks(ServerLevel level, Vec3 center, int radius, boolean forced) {
        ChunkPos middle = new ChunkPos(BlockPos.containing(center));
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                level.setChunkForced(middle.x + dx, middle.z + dz, forced);
            }
        }
    }

    private static void resetTickGuard() {
        guardAtTotalTicks = totalTicks;
        guardAtEntityTicks = -1;
    }

    /**
     * 每 40 tick 检查一次受测实体真的在走时钟。
     *
     * <p>这是本次自检踩过的坑的看门狗：实体不 tick 时，代码一个异常都不会抛，断言反而更容易通过
     * （"没逃"、"没融合"看起来都像"规则生效"）。所以宁可在这里明确失败。</p>
     *
     * @return {@code false} 表示已经判定失败并收尾，调用方应当立刻返回
     */
    private static boolean guardTicking(MinecraftServer server, Mob probe) {
        if (totalTicks - guardAtTotalTicks < 40) {
            return true;
        }
        int advanced = guardAtEntityTicks < 0 ? 40 : probe.tickCount - guardAtEntityTicks;
        guardAtTotalTicks = totalTicks;
        guardAtEntityTicks = probe.tickCount;
        if (advanced < 30) {
            check(false, "受测实体没有被 tick：40 tick 里它的 tickCount 只涨了 " + advanced + "（区块没有实体刻）");
            finish(server);
            return false;
        }
        return true;
    }

    private static List<GrudgeRemainsCrawlerEntity> crawlersNear() {
        return level.getEntitiesOfClass(GrudgeRemainsCrawlerEntity.class, box(spot, NEAR_RADIUS));
    }

    private static void remove(@Nullable LivingEntity entity) {
        if (entity != null) {
            entity.discard();
        }
    }

    /** 清空区域内的活体（自检自己放的、以及上一次跑留下的），玩家不动。 */
    private static void clearArea(ServerLevel level, Vec3 center, double radius) {
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, box(center, radius))) {
            if (!(living instanceof Player)) {
                living.discard();
            }
        }
    }

    private static AABB box(Vec3 center, double radius) {
        return new AABB(center, center).inflate(radius);
    }

    /**
     * 在世界出生点附近找一块"站得住"的地面：下方方块是实心面、上方两格没有碰撞箱、也不是液体。
     *
     * <p>专用服务器上出生点一定是已加载区块，因此在这个范围里找不需要额外加载区块；范围也刻意外扩得很
     * 小，免得把自检实体放到区块边界上、跑着跑着就不 tick 了。</p>
     */
    private static Vec3 findGround(ServerLevel level) {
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

    private static double horizontal(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static String format(Vec3 pos) {
        return String.format(Locale.ROOT, "(%.1f, %.1f, %.1f)", pos.x, pos.y, pos.z);
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String typeKey(EntityType<?> type) {
        return String.valueOf(EntityType.getKey(type));
    }
}
