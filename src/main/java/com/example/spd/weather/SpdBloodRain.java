package com.example.spd.weather;

import com.example.spd.Spd;
import com.example.spd.network.BloodRainPayload;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.TickEvent.ServerTickEvent;
import net.minecraftforge.network.PacketDistributor;

/**
 * 血雨天气的服务端权威状态（通用代码，不认识 Photon2）。
 *
 * <p>血雨是<b>主世界</b>的天气：自己抽签、自己计时，与 MC 原版的雨/雷暴互不干扰（可以同时下）。
 * 服务端只做三件事：决定开关、把开关发给主世界里的客户端、在下雨期间让感染地形的植物疯长
 * （{@link BloodRainGrowth}）。雨长什么样完全由客户端决定，见 {@code client/vfx/BloodRainClient}。</p>
 *
 * <p><b>为什么不写进存档</b>：天气是"此刻"的状态而不是存档属性，服务器重启就重新抽签 —— 与难度
 * （{@code SpdDifficultyState}，那个必须按世界记住）刚好相反，所以这边刻意用瞬时静态字段，
 * 并在主世界加载时清零。</p>
 *
 * <p>节奏：每 {@value #ROLL_INTERVAL_TICKS} tick 抽一次签（约 1/{@value #START_CHANCE_ONE_IN}），
 * 期望二十分钟上下一场；雷暴时概率提到 1/{@value #STORM_CHANCE_ONE_IN}。一场持续 2～5 分钟，
 * 结束后至少安静 {@value #MIN_GAP_TICKS} tick。全部参数都可以用 {@code /spd weather bloodrain}
 * 手动覆盖，方便调试与演出。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdBloodRain {

    /** 抽签间隔（tick）。 */
    private static final int ROLL_INTERVAL_TICKS = 600;
    /** 一次血雨的持续时长范围（tick）：2～5 分钟。 */
    public static final int MIN_DURATION_TICKS = 2 * 60 * 20;
    public static final int MAX_DURATION_TICKS = 5 * 60 * 20;
    /** 抽签命中率：1/40 ≈ 期望二十分钟一场。 */
    private static final int START_CHANCE_ONE_IN = 40;
    /** 雷暴时的命中率：1/15 —— 打雷本身就意味着天气在恶化。 */
    private static final int STORM_CHANCE_ONE_IN = 15;
    /** 一场结束之后的静默期（tick）：3 分钟。 */
    private static final int MIN_GAP_TICKS = 3 * 60 * 20;
    /** 周期性重发状态：客户端掉包或中途换维度也能自愈。 */
    private static final int RESYNC_INTERVAL_TICKS = 200;
    /** 雨幕强度倍率（客户端据此缩放雨量、雾气、音效与屏幕压边）。 */
    private static final float INTENSITY = 1.0F;
    /** 开始时给主世界玩家的一行提示。 */
    private static final Component START_MESSAGE = Component.literal(
            "血雨开始下起来了 —— 感染地形上的植物会疯狂生长（/spd weather 查看状态）");
    /** 结束时的一行提示。 */
    private static final Component STOP_MESSAGE = Component.literal("血雨停了。");
    /** 世界刚加载时的初始抽签延迟：给玩家一点安生时间。 */
    private static final int INITIAL_DELAY_TICKS = 2 * 60 * 20;

    /** 是否正在下血雨。 */
    private static boolean active;
    /** 剩余时长（tick）。 */
    private static int remainingTicks;
    /** 距离下一次抽签还有多少 tick。 */
    private static int nextRollTicks;
    /** 距离下一次重发状态还有多少 tick。 */
    private static int nextResyncTicks;
    /** 到这个世界为止下过几场（诊断用）。 */
    private static int totalEvents;

    private SpdBloodRain() {
    }

    public static boolean isActive() {
        return active;
    }

    public static int remainingTicks() {
        return remainingTicks;
    }

    public static int nextRollTicks() {
        return nextRollTicks;
    }

    public static int totalEvents() {
        return totalEvents;
    }

    // ---------- 事件 ----------

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        nextRollTicks = INITIAL_DELAY_TICKS;
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && Level.OVERWORLD.equals(level.dimension())) {
            // 新世界 / 读档都从"没在下雨"开始，并且重新给一段安生时间。
            active = false;
            remainingTicks = 0;
            nextRollTicks = INITIAL_DELAY_TICKS;
            nextResyncTicks = 0;
            totalEvents = 0;
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        if (overworld == null) {
            return;
        }
        if (active) {
            remainingTicks--;
            if (remainingTicks <= 0) {
                stop(server, "自然结束");
                return;
            }
            BloodRainGrowth.tick(server);
            BloodRainGameplay.tick(server);
            if (--nextResyncTicks <= 0) {
                nextResyncTicks = RESYNC_INTERVAL_TICKS;
                broadcast(server, true);
            }
            return;
        }
        if (nextRollTicks > 0) {
            nextRollTicks--;
            return;
        }
        nextRollTicks = ROLL_INTERVAL_TICKS;
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) {
            return;
        }
        int oneIn = overworld.isThundering() ? STORM_CHANCE_ONE_IN : START_CHANCE_ONE_IN;
        if (overworld.random.nextInt(oneIn) == 0) {
            start(server, MIN_DURATION_TICKS + overworld.random.nextInt(MAX_DURATION_TICKS - MIN_DURATION_TICKS + 1), "自然抽签");
        }
    }

    /** 进服补发：正在下雨时新来的玩家也要淋到。 */
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            push(player);
        }
    }

    /** 换维度补发：从下界回来要重新看到雨，去下界则要收掉。 */
    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            push(player);
        }
    }

    // ---------- 开关 ----------

    /** 开始下血雨；{@code ticks <= 0} 时用最短时长。 */
    public static void start(MinecraftServer server, int ticks, String reason) {
        if (server == null) {
            return;
        }
        active = true;
        remainingTicks = Math.max(20, ticks);
        // 自检按"这一场"统计催长次数，所以每次开始都清零。
        BloodRainGrowth.resetCounter();
        nextResyncTicks = RESYNC_INTERVAL_TICKS;
        totalEvents++;
        broadcast(server, true);
        Spd.LOGGER.info("[spd] 血雨开始（{}，预计 {} 分 {} 秒）", reason, remainingTicks / 1200, remainingTicks / 20 % 60);
    }

    /** 结束血雨。 */
    public static void stop(MinecraftServer server, String reason) {
        if (!active) {
            return;
        }
        BloodRainGameplay.clearWorship(server);
        active = false;
        remainingTicks = 0;
        // 结束后静默一段时间，避免"刚停又开始"的连绵雨。
        nextRollTicks = Math.max(nextRollTicks, MIN_GAP_TICKS);
        if (server != null) {
            broadcast(server, false);
        }
        Spd.LOGGER.info("[spd] 血雨结束（{}）", reason);
    }

    /** 强制开始（命令用）：跳过静默期。 */
    public static void forceStart(MinecraftServer server, int ticks) {
        start(server, ticks, "命令强制");
    }

    // ---------- 通知 ----------

    /**
     * 把天气变化告诉主世界里的玩家：一行文字 + 一个状态包。
     *
     * <p>服务端只说"在下 / 不下了"，雨长什么样全在客户端算（见 {@code client/weather}）——
     * 每个客户端只画自己身边那一块，因此不需要坐标、也不需要谁来触发。</p>
     */
    private static void broadcast(MinecraftServer server, boolean state) {
        Component message = state ? START_MESSAGE : STOP_MESSAGE;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level().dimension().equals(Level.OVERWORLD)) {
                player.sendSystemMessage(message);
                send(player, state);
            }
        }
    }

    /** 进服 / 换维度时补发当前状态（不在主世界的玩家收到的是"没在下"）。 */
    private static void push(ServerPlayer player) {
        boolean inOverworld = player.level().dimension().equals(Level.OVERWORLD);
        if (active && inOverworld) {
            player.sendSystemMessage(START_MESSAGE);
        }
        send(player, active && inOverworld);
    }

    /** 把状态发给一个客户端。 */
    private static void send(ServerPlayer player, boolean state) {
        com.example.spd.network.BloodRainPayloads.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BloodRainPayload(state, INTENSITY));
    }
}
