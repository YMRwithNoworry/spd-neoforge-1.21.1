package com.example.spd.difficulty;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * 难度的服务端消费点：把 {@link SpdDifficulty} 里的倍率真的接到游戏里。
 *
 * <p>这里只做三件事，其余三个消费点写在各自的实体类里（怨骸转化 / 爬噬者融合 / 怨骸末影对视）：</p>
 * <ol>
 *   <li><b>建世界时接管档位</b>：新世界的存档里没有难度数据时，把建世界界面选的那一档（
 *       {@link SpdDifficultySetup}）写进去；旧存档 / 专用服务器则保持存档里的值（首次为默认档）。</li>
 *   <li><b>怪物生命与攻击力缩放</b>：任何 {@code spd} 命名空间下的怪物进入世界时挂上两个
 *       <b>transient</b> 修饰符。用 transient 是有意的 —— 它不写进 NBT，于是每次从盘里读出来重新进入
 *       世界时都会按<b>当时</b>的难度重算，改档后连旧区块里睡着的怪都会跟着变。</li>
 *   <li><b>自然生成率</b>：低于 1 的档位按概率取消生成，高于 1 的档位额外补一只。</li>
 * </ol>
 *
 * <p><b>只作用于自然生成</b>：刷怪蛋、刷怪笼、命令召唤、繁殖、结构刷怪都不受生成率影响 —— 拿刷怪蛋
 * 摆场景时不该因为难度不同而多出一只。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdDifficultyEvents {

    /** 生命值倍率的修饰符 id（同一个 id 每次重挂前先删，绝不叠加）。 */
    private static final ResourceLocation HEALTH_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "difficulty_health");

    /** 攻击力倍率的修饰符 id。 */
    private static final ResourceLocation DAMAGE_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "difficulty_damage");

    /**
     * 主世界刚加载完时，它的存档里有没有难度数据。
     *
     * <p>原版的时序是「{@code LevelEvent.Load} → {@code setInitialSpawn}（新世界才会触发
     * {@code CreateSpawnPosition}）」，所以这个标记的作用是：把「存档里本来没有难度」这件事，
     * 一路带到紧接着的建世界回调里，只有那一次才允许用建世界界面选的档位覆盖默认值。</p>
     */
    private static boolean freshWorldData;

    /**
     * 本次加载的主世界是不是「这一轮刚建出来的新世界」。
     *
     * <p>只有新世界才会触发 {@code CreateSpawnPosition}，所以这个标记等价于「CreateSpawnPosition 来过」，
     * 用来把「刚建的新世界」与「装了本模组之前就存在、因而没有难度数据的旧存档」区分开
     * —— 两者在 {@link SpdDifficultyState#loadFrom} 眼里都是「没有数据」，但该做的事完全不同。</p>
     */
    private static boolean newWorldThisSession;

    private SpdDifficultyEvents() {
    }

    /** 本次加载的世界是不是新世界（供自检与诊断用）。 */
    public static boolean wasNewWorldThisSession() {
        return newWorldThisSession;
    }

    // ---------- 建世界：把界面选的档位写进新世界 ----------

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())) {
            return;
        }
        freshWorldData = SpdDifficultyState.loadFrom(level);
        newWorldThisSession = false;
        if (freshWorldData) {
            Spd.LOGGER.info("[spd] 这个存档还没有难度数据，先按默认档「{}」初始化", SpdDifficultyState.current().chineseName());
        } else {
            Spd.LOGGER.info("[spd] 世界难度：{}（{}）",
                    SpdDifficultyState.current().chineseName(), SpdDifficultyState.current().id());
        }
    }

    /**
     * 新世界创建（原版只在 {@code !levelData.isInitialized()} 时触发，读旧存档永远不会走到这里）。
     *
     * <p>两把锁同时成立才消费交接棒：存档里原本没有难度数据，且这确实是一次「建世界」。</p>
     */
    @SubscribeEvent
    public static void onCreateSpawnPosition(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        newWorldThisSession = true;
        if (!freshWorldData) {
            // 新世界但存档里已经有难度数据：只可能来自「用已有世界另存为新世界」这类流程，沿用原值。
            return;
        }
        freshWorldData = false;
        SpdDifficulty chosen = SpdDifficultySetup.consume();
        if (chosen == null) {
            // 专用服务器、或玩家根本没打开过建世界界面：沿用存档里刚初始化的默认档。
            Spd.LOGGER.info("[spd] 新世界没有建世界界面选中的档位，沿用默认档 {}（{}）",
                    SpdDifficultyState.current().chineseName(), SpdDifficultyState.current().id());
            return;
        }
        if (chosen == SpdDifficultyState.current()) {
            return;
        }
        SpdDifficultyState.set(level, chosen);
        Spd.LOGGER.info("[spd] 新世界按建世界界面的选择使用难度：{}（{}）", chosen.chineseName(), chosen.id());
    }

    // ---------- 怪物生命 / 攻击力 ----------

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        if (!SpdPrey.isSpdEntity(mob)) {
            return;
        }
        applyScaling(mob, !event.loadedFromDisk());
    }

    /**
     * 把当前难度写进一只 {@code spd} 怪物的属性里。
     *
     * @param freshSpawn 是否是「刚生成」而不是「从盘里读出来」：刚生成的回满血（原版在构造时就把血
     *                   设成了旧的上限，不改会留一截缺口），读盘的不动 —— 玩家打了一半的怪不该因为
     *                   重新加载区块而回血。两种情况都会把当前血量夹到新的上限以内。
     */
    public static void applyScaling(Mob mob, boolean freshSpawn) {
        SpdDifficulty difficulty = SpdDifficultyState.current();
        applyModifier(mob, Attributes.MAX_HEALTH, HEALTH_MODIFIER_ID, difficulty.mobHealthMultiplier() - 1.0D);
        applyModifier(mob, Attributes.ATTACK_DAMAGE, DAMAGE_MODIFIER_ID, difficulty.mobDamageMultiplier() - 1.0D);
        if (freshSpawn) {
            mob.setHealth(mob.getMaxHealth());
        } else {
            // 降档时上限会变小，当前血量必须夹回去，否则会留下「血条超过上限」的怪。
            mob.setHealth(Math.min(mob.getHealth(), mob.getMaxHealth()));
        }
    }

    /**
     * 改档后把已经加载出来的怪一起换算一遍。
     *
     * <p>只处理<b>已加载</b>的实体：没加载的区块在下次读出来时会走
     * {@link #onEntityJoinLevel} 自动按新难度重算，不需要在这里遍历整个世界。</p>
     */
    public static void rescaleLoadedMobs(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && SpdPrey.isSpdEntity(mob)) {
                    applyScaling(mob, false);
                }
            }
        }
    }

    private static void applyModifier(
            Mob mob, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        // 先删再挂：实体换维度、区块反复加载都会再次走到这里，不删就会叠成 2 倍、3 倍……
        instance.removeModifier(id);
        if (amount != 0.0D) {
            instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    // ---------- 自然生成率 ----------

    @SubscribeEvent
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        if (!SpdPrey.isSpdEntity(mob) || !isNaturalSpawn(event.getSpawnType())) {
            return;
        }
        float rate = SpdDifficultyState.current().spawnRateMultiplier();
        if (rate < 1.0F && mob.getRandom().nextFloat() >= rate) {
            // 稀一些：这一只根本不生成。
            // 必须先用 isAddedToLevel 挡一道：原版 Mob#setSpawnCancelled 对「已经进入世界的实体」
            // 直接抛 UnsupportedOperationException（它只在 Level#addFreshEntity 里被消费，
            // 加进来的怪再标"取消生成"没有意义）。自然生成路径上实体此时一定还没入世界，
            // 但别的模组/原版流程若在实体入世界后再走一次 finalizeSpawn，少了这道判断就是崩游戏。
            if (!mob.isAddedToLevel()) {
                event.setSpawnCancelled(true);
            }
            // 取消事件只是顺带把这次 finalizeSpawn 掐掉（EventHooks 里 isCanceled 就不调 finalizeSpawn）。
            event.setCanceled(true);
            return;
        }
        if (rate > 1.0F) {
            spawnExtras(mob, rate - 1.0F);
        }
    }

    /**
     * 额外补生成：倍率超过 1 的部分按概率折算成整数只，下一 tick 补在同一位置。
     *
     * <p>刻意<b>不</b>调用 {@code finalizeSpawn} —— 补出来的这只是「多一只」，不是「又生成了一次」，
     * 因此不会再触发本事件（这正是它不会指数增殖的原因）；属性与满血由
     * {@link #onEntityJoinLevel} 在它真正进入世界时补上。</p>
     */
    private static void spawnExtras(Mob mob, float extra) {
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }
        int count = (int) extra;
        if (mob.getRandom().nextFloat() < extra - count) {
            count++;
        }
        if (count <= 0) {
            return;
        }
        // 位置朝向先固定下来：本体下一 tick 可能已经走开或被清掉了。
        final int extraCount = count;
        double x = mob.getX();
        double y = mob.getY();
        double z = mob.getZ();
        float yaw = mob.getYRot();
        var type = mob.getType();
        server.execute(() -> {
            for (int i = 0; i < extraCount; i++) {
                Entity created = type.create(level);
                if (!(created instanceof Mob copy)) {
                    continue;
                }
                copy.moveTo(x, y, z, yaw, 0.0F);
                copy.setYHeadRot(yaw);
                level.addFreshEntity(copy);
            }
        });
    }

    /** 只有自然生成（含区块生成与结构刷怪）受生成率影响，刷怪蛋 / 刷怪笼 / 命令都不算。 */
    private static boolean isNaturalSpawn(MobSpawnType type) {
        return type == MobSpawnType.NATURAL
                || type == MobSpawnType.CHUNK_GENERATION
                || type == MobSpawnType.STRUCTURE;
    }

    // ---------- 让玩家知道现在是哪一档 ----------

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        SpdDifficulty difficulty = SpdDifficultyState.current();
        event.getEntity().displayClientMessage(
                Component.translatable("spd.difficulty.joined", difficulty.displayName()), false);
    }
}
