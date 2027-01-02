package com.example.spd.weather;

import com.example.spd.Spd;
import com.example.spd.worldgen.SpdBiomes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdAcidRain {

    private static final TagKey<Block> ACID_RAIN_IMMUNE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "acid_rain_immune"));

    /** 抽签间隔（tick）。 */
    private static final int ROLL_INTERVAL_TICKS = 600;
    /** 一次酸雨的持续时长范围（tick）：2～5 分钟。 */
    public static final int MIN_DURATION_TICKS = 2 * 60 * 20;
    public static final int MAX_DURATION_TICKS = 5 * 60 * 20;
    /** 抽签命中率：1/40 ≈ 期望二十分钟一场。 */
    private static final int START_CHANCE_ONE_IN = 40;
    /** 雷暴时的命中率：1/15 —— 打雷本身就意味着天气在恶化。 */
    private static final int STORM_CHANCE_ONE_IN = 15;
    /** 一场结束之后的静默期（tick）：3 分钟。 */
    private static final int MIN_GAP_TICKS = 3 * 60 * 20;
    /** 结束时的一行提示。 */
    private static final Component STOP_MESSAGE = Component.literal("酸雨停了。");
    /** 世界刚加载时的初始抽签延迟：给玩家一点安生时间。 */
    private static final int INITIAL_DELAY_TICKS = 2 * 60 * 20;

    /** 是否正在下酸雨。 */
    private static boolean active;
    /** 剩余时长（tick）。 */
    private static int remainingTicks;
    /** 距离下一次抽签还有多少 tick。 */
    private static int nextRollTicks;
    private static int playerCursor;
    private static int totalEvents;

    private SpdAcidRain() {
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
            playerCursor = 0;
            totalEvents = 0;
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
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
            sampleSurface(overworld);
            return;
        }
        if (StormDisaster.active()) return;
        if (nextRollTicks > 0) {
            nextRollTicks--;
            return;
        }
        nextRollTicks = ROLL_INTERVAL_TICKS;
        List<ServerPlayer> players = overworld.players();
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

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) push(player);
    }

    public static boolean isActive(Level level) {
        return active && !level.isClientSide && level.dimension() == Level.OVERWORLD;
    }

    // Round-robin limits the whole dimension to four surface probes every four ticks.
    private static void sampleSurface(ServerLevel level) {
        if (level.getGameTime() % 4 != 0) return;
        var players = level.players();
        int budget = Math.min(4, players.size());
        for (int i = 0; i < budget; i++) {
            if (playerCursor >= players.size()) playerCursor = 0;
            var player = players.get(playerCursor++);
            if (player.isSpectator()) continue;
            int x = player.getBlockX() + level.random.nextInt(97) - 48;
            int z = player.getBlockZ() + level.random.nextInt(97) - 48;
            strike(level, x, z);
        }
    }

    static boolean strike(ServerLevel level, int x, int z) {
        // Check neighbors too: removing a block notifies the adjacent columns.
        if (!level.hasChunksAt(x - 1, z - 1, x + 1, z + 1)) return false;
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        if (y < level.getMinBuildHeight()) return false;
        BlockPos pos = new BlockPos(x, y, z);
        var state = level.getBlockState(pos);
        if (state.isAir() || state.liquid() || state.getDestroySpeed(level, pos) < 0) return false;
        if (state.is(ACID_RAIN_IMMUNE) || level.getBiome(pos).is(SpdBiomes.CYST_HIGHLANDS)) return false;
        return level.random.nextBoolean() && level.removeBlock(pos, false);
    }

    // ---------- 开关 ----------

    /** 开始下酸雨；{@code ticks <= 0} 时用最短时长。 */
    public static void start(MinecraftServer server, int ticks, String reason) {
        if (server == null) {
            return;
        }
        StormDisaster.stop(server);
        active = true;
        remainingTicks = Math.max(20, ticks);
        totalEvents++;
        broadcast(server, true);
        Spd.LOGGER.info("[spd] 酸雨开始（{}，预计 {} 分 {} 秒）", reason, remainingTicks / 1200, remainingTicks / 20 % 60);
    }

    /** 结束酸雨。 */
    public static void stop(MinecraftServer server, String reason) {
        if (!active) {
            return;
        }
        active = false;
        remainingTicks = 0;
        nextRollTicks = Math.max(nextRollTicks, MIN_GAP_TICKS);
        if (server != null) {
            broadcast(server, false);
        }
        Spd.LOGGER.info("[spd] 酸雨结束（{}）", reason);
    }

    /** 强制开始（命令用）：跳过静默期。 */
    public static void forceStart(MinecraftServer server, int ticks) {
        start(server, ticks, "命令强制");
    }

    // ---------- 通知 ----------

    /**
     * 向主世界玩家同步天气状态；只在酸雨结束时发送聊天提示。
     */
    private static void broadcast(MinecraftServer server, boolean state) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level().dimension().equals(Level.OVERWORLD)) {
                if (!state) {
                    player.sendSystemMessage(STOP_MESSAGE);
                }
                send(player, state);
            }
        }
    }

    /** 进服 / 换维度时补发客户端酸雨状态包（非主世界按未下雨处理）。 */
    private static void push(ServerPlayer player) {
        boolean inOverworld = player.level().dimension().equals(Level.OVERWORLD);
        send(player, active && inOverworld);
    }

    /** 把状态发给一个客户端。 */
    private static void send(ServerPlayer player, boolean state) {
        player.setData(Spd.ACID_RAIN, state);
    }
}
