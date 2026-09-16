package com.example.spd.advancement;

import com.example.spd.Spd;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * 成就发放工具：只负责把 JSON 里以 {@code minecraft:impossible} 作为 criterion 的成就发给玩家。
 *
 * <p>普通可被原版触发器覆盖的成就（获得物品、击杀、进入群系、获得效果等）不经过这里，
 * 只有模组自己的事件才需要调用本类。</p>
 */
public final class SpdAdvancements {

    // ---------- 序章 ----------
    public static final String ROOT = "root";

    // ---------- 遗恨与怨铸 ----------
    public static final String LINGERING_REGRET = "lingering_regret";
    public static final String BONE_HANDLE = "bone_handle";
    public static final String LIQUID_GOLD_RAW = "liquid_gold_raw";
    public static final String LIQUID_GOLD = "liquid_gold";
    public static final String GRUDGE_CONDENSATE = "grudge_condensate";
    public static final String FORGED_POWDER = "forged_powder";
    public static final String FORGED_INGOT = "forged_ingot";
    public static final String FORGED_TOOL = "forged_tool";
    public static final String FORGED_ARMORY = "forged_armory";

    // ---------- 怨林 ----------
    public static final String ENTER_GROVE = "enter_grove";
    public static final String HATEFUL_GRASS_SHEAR = "hateful_grass_shear";
    public static final String PURIFYING_WATER = "purifying_water";
    public static final String SHRINE_BRICKS = "shrine_bricks";
    public static final String ENTANGLING_VINE = "entangling_vine";
    public static final String GRUDGE_THORNS = "grudge_thorns";
    public static final String MOLD_ZOMBIE_KILL = "mold_zombie_kill";
    public static final String MOLD_HUSK_KILL = "mold_husk_kill";
    public static final String HYSTERIA_WITNESS = "hysteria_witness";

    // ---------- 怨骸爬噬者 ----------
    public static final String CRAWLER_SEEN = "crawler_seen";
    public static final String CRAWLER_BITE = "crawler_bite";
    public static final String CRAWLER_TIER3 = "crawler_tier3";
    public static final String CRAWLER_FUSION = "crawler_fusion";

    // ---------- 怨渊海 ----------
    public static final String ENTER_ABYSSAL_SEA = "enter_abyssal_sea";
    public static final String DROWNING_GRUDGE = "drowning_grudge";
    public static final String DROWNING_MAX = "drowning_max";
    public static final String SUNKEN_TEMPLE = "sunken_temple";
    public static final String REACTION_VESSEL_REMAINS = "reaction_vessel_remains";
    public static final String QUICKSILVER_VENT = "quicksilver_vent";
    public static final String DARK_GOLD_SILT = "dark_gold_silt";
    public static final String SILT_GAMBLE = "silt_gamble";
    public static final String HATEVEIN_SEA_PICKLE = "hatevein_sea_pickle";
    public static final String GRUDGE_GUARDIAN = "grudge_guardian";
    public static final String ABYSSAL_PRESSURE = "abyssal_pressure";
    public static final String ALL_ABYSSAL = "all_abyssal";

    // ---------- 怨骸末影 ----------
    public static final String GRIEVEWRAITH_GAZE = "grievewraith_gaze";
    public static final String GAZE_BREAK = "gaze_break";
    public static final String GRIEVEWRAITH_KILL = "grievewraith_kill";
    public static final String BONE_SHARD = "bone_shard";
    public static final String HATEFIRE_CORE = "hatefire_core";
    public static final String AWAKENED = "awakened";
    public static final String EXECUTED = "executed";
    public static final String HATRED_CHAIN = "hatred_chain";
    public static final String FIVE_GRUDGES = "five_grudges";

    /** 怨渊海支线全部普通成就；{@link #ALL_ABYSSAL} 会检查这些是否都完成。 */
    public static final String[] ABYSSAL_ACHIEVEMENTS = {
        ENTER_ABYSSAL_SEA,
        DROWNING_GRUDGE,
        DROWNING_MAX,
        SUNKEN_TEMPLE,
        REACTION_VESSEL_REMAINS,
        QUICKSILVER_VENT,
        DARK_GOLD_SILT,
        SILT_GAMBLE,
        HATEVEIN_SEA_PICKLE,
        GRUDGE_GUARDIAN,
        ABYSSAL_PRESSURE
    };

    private static final String IMPOSSIBLE_CRITERION = "impossible";

    private SpdAdvancements() {
    }

    /** 把某个 {@code spd:<path>} 成就直接发给玩家；已获得时 {@code award} 会自动忽略。 */
    public static void award(ServerPlayer player, String path) {
        AdvancementHolder holder = holder(player, path);
        if (holder != null) {
            player.getAdvancements().award(holder, IMPOSSIBLE_CRITERION);
        }
    }

    /** 对以 (x,y,z) 为球心、radius 格内的所有服务端玩家发成就。 */
    public static void awardNearby(Level level, double x, double y, double z, double radius, String path) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        double radiusSqr = radius * radius;
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(x, y, z) <= radiusSqr) {
                award(player, path);
            }
        }
    }

    /** 该玩家是否已经完成指定成就。 */
    public static boolean isDone(ServerPlayer player, String path) {
        AdvancementHolder holder = holder(player, path);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** 是否所有指定成就都已完成。 */
    public static boolean areAllDone(ServerPlayer player, String... paths) {
        for (String path : paths) {
            if (!isDone(player, path)) {
                return false;
            }
        }
        return true;
    }

    private static AdvancementHolder holder(ServerPlayer player, String path) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return null;
        }
        return server.getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, path));
    }
}
