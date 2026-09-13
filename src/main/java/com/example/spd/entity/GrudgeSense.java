package com.example.spd.entity;

import com.example.spd.Spd;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * “怨恨值”读写与查询：怨骸爬噬者的仇恨感知所依赖的唯一数据源。
 *
 * <p>爬噬者不看视觉，只按玩家身上累积的怨恨值决定是否敌对：</p>
 * <ul>
 *   <li>玩家攻击感染生物（本模组命名空间下的一切 {@link Monster}）会累积怨恨值；</li>
 *   <li>玩家身上携带感染材料（物品标签 {@code spd:infectious_materials}）会被直接锁定；</li>
 *   <li>怨恨值随时间缓慢衰减，因此玩家停手一段时间后就能重新回到“平静”状态。</li>
 * </ul>
 *
 * <p>数值存放在玩家的持久化数据里，衰减用“上次结算的游戏刻”惰性计算，不需要额外的 tick 监听器。</p>
 */
public final class GrudgeSense {

    /** 达到该怨恨值即被爬噬者视为敌对。 */
    public static final int HOSTILE_THRESHOLD = 20;

    /** 攻击一次感染生物累积的怨恨值。 */
    public static final int GRUDGE_PER_HIT = 5;

    /** 每 30 秒衰减 1 点。 */
    private static final long DECAY_INTERVAL_TICKS = 30L * 20L;

    private static final String KEY_VALUE = "spd_grudge_value";
    private static final String KEY_LAST_TICK = "spd_grudge_last_tick";
    private static final String KEY_INFECTIOUS_CACHE = "spd_infectious_cache";
    private static final String KEY_INFECTIOUS_TICK = "spd_infectious_tick";

    /** 背包感染材料扫描结果的缓存时长（tick）。 */
    private static final long INFECTIOUS_CACHE_TICKS = 20L;

    /** 感染材料标签：携带即被锁定。 */
    private static final TagKey<Item> INFECTIOUS_MATERIALS = TagKey.create(
            BuiltInRegistries.ITEM.key(),
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "infectious_materials"));

    private GrudgeSense() {
    }

    /**
     * 记录一次“对感染生物的攻击”。
     */
    public static void addGrudge(Player player, int amount) {
        CompoundTag data = player.getPersistentData();
        int current = readDecayed(player, data);
        data.putInt(KEY_VALUE, current + amount);
        data.putLong(KEY_LAST_TICK, player.level().getGameTime());
    }

    /**
     * 读取当前（已按时间衰减过的）怨恨值。
     */
    public static int getGrudge(Player player) {
        return readDecayed(player, player.getPersistentData());
    }

    /**
     * 玩家是否处于“平静”状态：既没有怨恨值，也没携带感染材料。
     */
    public static boolean isCalm(Player player) {
        return !isHostileTowards(player);
    }

    /**
     * 爬噬者是否应该把该玩家当作目标。
     */
    public static boolean isHostileTowards(Player player) {
        if (player.isCreative() || player.isSpectator()) {
            return false;
        }
        return getGrudge(player) >= HOSTILE_THRESHOLD || carriesInfectiousMaterials(player);
    }

    /**
     * 玩家背包（含副手与快捷栏）里是否带着感染材料。
     *
     * <p>这个判定会被怨骸爬噬者的两个目标/避让 AI <b>每 tick 各问一次</b>，而一次全背包扫描是
     * 37 个槽位。因此把结果按 {@link #INFECTIOUS_CACHE_TICKS} tick 缓存在玩家持久化数据里，
     * 把背包扫描次数降到 1/20；代价只是拾取/丢下感染材料后最多 20 tick 才被察觉。</p>
     */
    public static boolean carriesInfectiousMaterials(Player player) {
        CompoundTag data = player.getPersistentData();
        long now = player.level().getGameTime();
        if (data.contains(KEY_INFECTIOUS_TICK)
                && now - data.getLong(KEY_INFECTIOUS_TICK) < INFECTIOUS_CACHE_TICKS) {
            return data.getBoolean(KEY_INFECTIOUS_CACHE);
        }
        boolean found = scanForInfectiousMaterials(player);
        data.putBoolean(KEY_INFECTIOUS_CACHE, found);
        data.putLong(KEY_INFECTIOUS_TICK, now);
        return found;
    }

    private static boolean scanForInfectiousMaterials(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (isInfectious(stack)) {
                return true;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (isInfectious(stack)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isInfectious(ItemStack stack) {
        return !stack.isEmpty() && stack.is(INFECTIOUS_MATERIALS);
    }

    /**
     * 该实体是否属于“感染生物”：本模组命名空间下的怪物。
     */
    public static boolean isInfectedMob(Entity entity) {
        if (!(entity instanceof Monster)) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return id != null && Spd.MOD_ID.equals(id.getNamespace());
    }

    /**
     * 读取并按经过的游戏刻惰性衰减，必要时把结果写回。
     */
    private static int readDecayed(Player player, CompoundTag data) {
        int stored = Math.max(0, data.getInt(KEY_VALUE));
        if (stored == 0) {
            return 0;
        }
        long now = player.level().getGameTime();
        long last = data.contains(KEY_LAST_TICK) ? data.getLong(KEY_LAST_TICK) : now;
        long elapsed = Math.max(0L, now - last);
        int decayed = (int) Math.min(stored, elapsed / DECAY_INTERVAL_TICKS);
        int remaining = stored - decayed;
        if (remaining == 0) {
            data.remove(KEY_VALUE);
            data.remove(KEY_LAST_TICK);
            return 0;
        }
        if (decayed > 0) {
            data.putInt(KEY_VALUE, remaining);
            data.putLong(KEY_LAST_TICK, now);
        }
        return remaining;
    }
}
