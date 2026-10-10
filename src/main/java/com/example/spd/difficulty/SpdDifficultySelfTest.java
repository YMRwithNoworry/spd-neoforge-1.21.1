package com.example.spd.difficulty;

import com.example.spd.Spd;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.server.ServerStartedEvent;

/**
 * 难度系统的开发期自检。<b>传了系统属性 {@code spd.difficulty.selfTest=true} 才会执行</b>，
 * 平时这个类里没有任何代码会被调用（和 {@code VfxAssetValidator}、{@code SkillVfxSelfTest} 一个套路）。
 *
 * <p>验证的是四条链路，全部打 {@code [难度自检]} 前缀写进日志：</p>
 * <ol>
 *   <li><b>建世界交接棒</b>：启动前先 {@link SpdDifficultySetup#arm} 一个非默认档，若这次跑的是
 *       全新存档，世界难度就应该是它 —— 这证明「建世界界面里选的档位真的被写进了新世界」；</li>
 *   <li><b>命令</b>：{@code /spd difficulty list} 与 {@code set} 走的是真实 Brigadier 分发；</li>
 *   <li><b>属性缩放</b>：现场召唤一只 {@code spd:mold_zombie}，逐档改难度并打印它的生命上限 ——
 *       改档时已经站在场上的怪也要立刻跟着变；</li>
 *   <li><b>存档</b>：结束时把难度写回默认档，确认 {@link SpdDifficultyState} 与存档数据一致。</li>
 * </ol>
 *
 * <p>跑法：{@code ./gradlew.bat runServer -PdifficultySelfTest}（全新存档才有第 1 条的可判定结论，
 * 见 {@code build.gradle} 里的说明）。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class SpdDifficultySelfTest {

    /** 开关：只有显式传 {@code -Dspd.difficulty.selfTest=true} 才跑（客户端自检读的是同一个属性）。 */
    public static final String PROPERTY = "spd.difficulty.selfTest";

    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty(PROPERTY, "false"));

    /** 自检里故意挑一个非默认档，这样「交接棒生效」与「退回默认档」才能区分开。 */
    private static final SpdDifficulty ARM_FOR_TEST = SpdDifficulty.VERY_EASY;

    /** 自检用实体标记，结束时按它清场。 */
    private static final String TAG = "spd_difficulty_selftest";

    private static boolean ran;

    private SpdDifficultySelfTest() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        if (!ENABLED) {
            return;
        }
        // 必须在任何世界加载之前把交接棒放好：新世界是在 LevelEvent.Load 之后紧接着被
        // CreateSpawnPosition 定档的，晚了就来不及。
        SpdDifficultySetup.arm(ARM_FOR_TEST);
        MinecraftForge.EVENT_BUS.addListener(SpdDifficultySelfTest::onServerStarted);
        Spd.LOGGER.info("[难度自检] 已开启，交接棒预置为 {}（仅全新存档会用它）", ARM_FOR_TEST.chineseName());
    }

    private static void onServerStarted(ServerStartedEvent event) {
        if (ran) {
            return;
        }
        ran = true;
        MinecraftServer server = event.getServer();
        CommandSourceStack source = server.createCommandSourceStack();
        try {
            runChecks(server, source);
        } catch (Throwable throwable) {
            Spd.LOGGER.error("[难度自检] 失败", throwable);
        }
    }

    private static void runChecks(MinecraftServer server, CommandSourceStack source) {
        // 1) 三种存档形态各验一条：
        //    新世界 → 难度应当就是启动前 arm 的那一档（建世界界面选的档位真的生效了）；
        //    有数据的旧存档 → 读回来的应当是上一轮写进去的档位（难度真的存下来了）；
        //    没数据的旧存档（装了本模组之前就存在）→ 默认档，绝不乱改老存档。
        SpdDifficulty startup = SpdDifficultyState.current();
        if (SpdDifficultyEvents.wasNewWorldThisSession()) {
            Spd.LOGGER.info("[难度自检] {} 新世界启动难度 = {}（期望建世界交接棒里的 {}）",
                    startup == ARM_FOR_TEST ? "PASS" : "FAIL",
                    startup.chineseName(), ARM_FOR_TEST.chineseName());
        } else if (SpdDifficultyState.hadDataOnLoad()) {
            Spd.LOGGER.info("[难度自检] INFO 旧存档启动难度 = {}（从存档读回，期望 = 上一轮收尾写入的档位）",
                    startup.chineseName());
        } else {
            Spd.LOGGER.info("[难度自检] {} 无难度数据的旧存档读到 {}（期望默认档 {}）",
                    startup == SpdDifficulty.defaultDifficulty() ? "PASS" : "FAIL",
                    startup.chineseName(), SpdDifficulty.defaultDifficulty().chineseName());
        }

        // 2) 命令：list / set 走真实分发。
        exec(server, source, "spd difficulty list");

        // 3) 属性缩放：先从最难档开始召唤，再逐档改，看同一只怪的上限有没有跟着动。
        exec(server, source, "spd difficulty set " + SpdDifficulty.INHUMAN.id());
        exec(server, source, "summon spd:mold_zombie ~ ~ ~ {Tags:[\"" + TAG + "\"],PersistenceRequired:1b}");
        logMobAttributes(server, "召唤后（" + SpdDifficultyState.current().chineseName() + "）");

        exec(server, source, "spd difficulty set " + SpdDifficulty.VERY_EASY.id());
        logMobAttributes(server, "改档后（" + SpdDifficultyState.current().chineseName() + "）");

        exec(server, source, "spd difficulty get");

        // 4) 自然生成率：走原版自然生成用的同一条事件通道，看两个方向都真的生效。
        checkSpawnRate(server, source);

        // 5) 收尾：回到启动时的档位，清掉自检实体。
        //    刻意还原成「启动档」而不是硬写默认档：这样下一次拿同一个存档启动时，
        //    「难度有没有真的写进存档」才验证得了（期望读到本次的启动档）。
        exec(server, source, "kill @e[tag=" + TAG + "]");
        exec(server, source, "spd difficulty set " + startup.id());
        // 强制落盘：存档数据是懒写的，自检经常是被外部直接杀进程结束的，
        // 不显式存一次，「难度有没有真的写进存档」这条就无从验证下一轮。
        server.saveEverything(true, true, true);
        Spd.LOGGER.info("[难度自检] 结束（难度已还原为启动档 {}，存档数据已强制落盘）", startup.chineseName());
    }

    /**
     * 自然生成率自检。
     *
     * <p>刷怪蛋 / {@code /summon} 走的是 {@code MobSpawnType.COMMAND}，按设计<b>不受</b>生成率影响，
     * 所以这里直接调原版自然生成用的那条通道 {@link EventHooks#finalizeMobSpawn}（MinecraftForge 的
     * coremod 把 {@code NaturalSpawner} 里的调用重定向到它），两侧各验一次：</p>
     * <ul>
     *   <li>倍率 &gt; 1（最难档 ×2）：一次自然生成应当变成两只；</li>
     *   <li>倍率 &lt; 1（超简单 ×0.4）：反复触发，应当有一部分被取消（期望约六成）。</li>
     * </ul>
     *
     * <p><b>两个细节都是踩出来的</b>：其一，{@code setSpawnCancelled} 对已经进入世界的实体会抛异常，
     * 所以这里用 {@code EntityType#create} 造<b>还没入世界</b>的实体来跑 —— 这正是自然生成时的状态；
     * 其二，补生成的那只被排到本 tick 之后，判定必须用 {@code server.execute} 也排到它后面
     * （同一个任务队列，顺序有保证）。</p>
     */
    private static void checkSpawnRate(MinecraftServer server, CommandSourceStack source) {
        ServerLevel level = server.overworld();
        Vec3 at = source.getPosition();

        // 先清场，让"补生成了几只"数得干净。
        exec(server, source, "kill @e[type=spd:mold_zombie]");

        // (a) 倍率 > 1：一次自然生成应当补出一只（本体自始至终都不入世界，所以增量应当正好 1）。
        exec(server, source, "spd difficulty set " + SpdDifficulty.INHUMAN.id());
        Mob seed = createUnspawned(level, at);
        if (seed != null) {
            // 数增量而不是数总数：`/kill` 掉的实体在**同一 tick 内**仍留在实体查找表里
            // （EntityManager 要到下一次 tick 才重建分区），数总数会把它一起算进来。
            int before = countZombies(level, at);
            ForgeEventFactory.onFinalizeSpawn(
                    seed, level, level.getCurrentDifficultyAt(seed.blockPosition()), MobSpawnType.NATURAL, null, null);
            server.execute(() -> {
                int spawned = countZombies(level, at) - before;
                Spd.LOGGER.info("[难度自检] {} 生成率 ×{}：1 次自然生成 → 补生成 {} 只（期望 1）",
                        spawned == 1 ? "PASS" : "FAIL", SpdDifficulty.INHUMAN.spawnRateMultiplier(), spawned);
            });
        }

        // (b) 倍率 < 1：反复触发，统计被取消的次数。
        exec(server, source, "spd difficulty set " + SpdDifficulty.VERY_EASY.id());
        int trials = 20;
        int cancelled = 0;
        for (int i = 0; i < trials; i++) {
            Mob mob = createUnspawned(level, at);
            if (mob == null) {
                continue;
            }
            ForgeEventFactory.onFinalizeSpawn(
                    mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.NATURAL, null, null);
            if (mob.isSpawnCancelled()) {
                cancelled++;
            }
            // 本来就没入世界，丢掉引用即可。
        }
        // 期望 20 × 0.6 = 12 次；只要明显不是「全取消」或「全不取消」就算这条通了。
        boolean rateOk = cancelled > 0 && cancelled < trials;
        Spd.LOGGER.info("[难度自检] {} 生成率 ×{}：{} 次自然生成里取消 {} 次（期望约 {}）",
                rateOk ? "PASS" : "FAIL",
                SpdDifficulty.VERY_EASY.spawnRateMultiplier(), trials, cancelled,
                Math.round(trials * (1.0F - SpdDifficulty.VERY_EASY.spawnRateMultiplier())));

        exec(server, source, "kill @e[tag=" + TAG + "]");
        exec(server, source, "kill @e[type=spd:mold_zombie]");
    }

    /**
     * 造一只<b>还没进入世界</b>的怨骸僵尸 —— 这正是自然生成时 {@code finalizeSpawn} 拿到的状态。
     *
     * <p>不能拿已经 {@code /summon} 出来的实体来跑：{@code Mob#setSpawnCancelled} 对已入世界的实体
     * 直接抛 {@code UnsupportedOperationException}（见 {@link SpdDifficultyEvents#onFinalizeSpawn}）。</p>
     */
    @Nullable
    private static Mob createUnspawned(ServerLevel level, Vec3 at) {
        Mob mob = Spd.MOLD_ZOMBIE.get().create(level);
        if (mob != null) {
            mob.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        }
        return mob;
    }

    /** 在控制台位置召唤一只带自检标记的怨骸僵尸，返回它（找不到就返回 null）。 */
    @Nullable
    private static Mob summonTagged(MinecraftServer server, CommandSourceStack source) {
        exec(server, source, "summon spd:mold_zombie ~ ~ ~ {Tags:[\"" + TAG + "\"],PersistenceRequired:1b}");
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && mob.getTags().contains(TAG)) {
                    return mob;
                }
            }
        }
        return null;
    }

    /**
     * 数一数某个位置附近有几只<b>活着</b>的怨骸僵尸（补生成的那只没有标记，所以按类型数）。
     *
     * <p>必须过滤 {@code isAlive()}：{@code /kill} 掉的实体在同一 tick 内还留在实体查找表里，
     * 不过滤会把刚杀掉的算进来。</p>
     */
    private static int countZombies(ServerLevel level, Vec3 at) {
        return level.getEntitiesOfClass(
                        Mob.class,
                        new AABB(at, at).inflate(8.0D),
                        mob -> mob.isAlive() && mob.getType() == Spd.MOLD_ZOMBIE.get())
                .size();
    }

    private static void exec(MinecraftServer server, CommandSourceStack source, String command) {
        server.getCommands().performPrefixedCommand(source, command);
        Spd.LOGGER.info("[难度自检] 执行 `{}`", command);
    }

    /** 把场上那只自检怪的生命上限 / 攻击力打出来。 */
    private static void logMobAttributes(MinecraftServer server, String stage) {
        List<Mob> found = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && mob.getTags().contains(TAG)) {
                    found.add(mob);
                }
            }
        }
        if (found.isEmpty()) {
            Spd.LOGGER.warn("[难度自检] {} —— 没找到自检怪", stage);
            return;
        }
        for (Mob mob : found) {
            AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
            AttributeInstance damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            Spd.LOGGER.info("[难度自检] {} —— {} 生命上限 {}（当前 {}）攻击力 {}",
                    stage,
                    mob.getType().getDescription().getString(),
                    health == null ? "-" : round(health.getValue()),
                    round(mob.getHealth()),
                    damage == null ? "-" : round(damage.getValue()));
        }
    }

    private static String round(double value) {
        return String.valueOf(Math.round(value * 100.0D) / 100.0D);
    }
}
