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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Development self-test for the SPD difficulty game rule and its gameplay effects.
 * Runs only when {@code spd.difficulty.selfTest=true} is set.
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class SpdDifficultySelfTest {
    public static final String PROPERTY = "spd.difficulty.selfTest";
    private static final boolean ENABLED = Boolean.parseBoolean(System.getProperty(PROPERTY, "false"));
    private static final String TAG = "spd_difficulty_selftest";
    private static boolean ran;

    private SpdDifficultySelfTest() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        if (!ENABLED) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(SpdDifficultySelfTest::onServerStarted);
        Spd.LOGGER.info("[难度自检] 已开启，将验证游戏规则与难度效果");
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
        SpdDifficulty startup = SpdDifficultyState.current();
        int storedValue = server.overworld().getGameRules().getInt(SpdDifficultyGameRules.SPD_DIFFICULTY);
        SpdDifficulty stored = SpdDifficulty.byGameRuleValue(storedValue);
        Spd.LOGGER.info("[难度自检] {} 启动缓存={}，游戏规则={}，旧存档数据={}",
                stored == startup ? "PASS" : "FAIL", startup.id(), storedValue, SpdDifficultyState.hadDataOnLoad());

        exec(server, source, "spd difficulty list");

        exec(server, source, "gamerule spdDifficulty 99");
        boolean invalidValueReset = server.overworld().getGameRules().getInt(SpdDifficultyGameRules.SPD_DIFFICULTY)
                == SpdDifficulty.defaultDifficulty().gameRuleValue()
                && SpdDifficultyState.current() == SpdDifficulty.defaultDifficulty();
        Spd.LOGGER.info("[难度自检] {} 超出范围的游戏规则值回退到普通档", invalidValueReset ? "PASS" : "FAIL");

        exec(server, source, "gamerule spdDifficulty " + SpdDifficulty.INHUMAN.gameRuleValue());
        boolean gameruleApplied = SpdDifficultyState.current() == SpdDifficulty.INHUMAN;
        exec(server, source, "summon spd:mold_zombie ~ ~ ~ {Tags:[\"" + TAG + "\"],PersistenceRequired:1b}");
        logMobAttributes(server, "游戏规则设为最难档后");
        Spd.LOGGER.info("[难度自检] {} 游戏规则变更即时更新难度缓存", gameruleApplied ? "PASS" : "FAIL");

        exec(server, source, "gamerule spdDifficulty " + SpdDifficulty.VERY_EASY.gameRuleValue());
        boolean lowerDifficultyApplied = SpdDifficultyState.current() == SpdDifficulty.VERY_EASY;
        logMobAttributes(server, "游戏规则改为超简单后（检查场上怪物是否同步缩放）");
        Spd.LOGGER.info("[难度自检] {} 游戏规则改档即时生效", lowerDifficultyApplied ? "PASS" : "FAIL");
        exec(server, source, "spd difficulty get");

        checkSpawnRate(server, source);

        exec(server, source, "kill @e[tag=" + TAG + "]");
        exec(server, source, "gamerule spdDifficulty " + startup.gameRuleValue());
        server.saveEverything(true, true, true);
        Spd.LOGGER.info("[难度自检] 结束（难度已还原为启动档 {}，游戏规则已强制落盘）", startup.chineseName());
    }

    /**
     * 自然生成率自检。
     *
     * <p>刷怪蛋 / {@code /summon} 走的是 {@code MobSpawnType.COMMAND}，按设计<b>不受</b>生成率影响，
     * 所以这里直接调原版自然生成用的那条通道 {@link EventHooks#finalizeMobSpawn}（NeoForge 的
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
            EventHooks.finalizeMobSpawn(
                    seed, level, level.getCurrentDifficultyAt(seed.blockPosition()), MobSpawnType.NATURAL, null);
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
            EventHooks.finalizeMobSpawn(
                    mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.NATURAL, null);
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
