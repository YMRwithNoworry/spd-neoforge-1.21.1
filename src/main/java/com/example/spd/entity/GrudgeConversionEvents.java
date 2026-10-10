package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.infection.InfectionEvidence;
import com.example.spd.infection.WorldInfectionData;
import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultyState;
import com.example.spd.entity.ai.SpdPrey;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * 怨骸转化：本模组生物击杀<b>非本模组生物</b>时，把尸体"感染"成一只本模组的生物。
 *
 * <p><b>变成哪一只</b>：先查 {@link #COUNTERPARTS} 这张对应表（僵尸系 → 怨骸僵尸、尸壳 → 怨烬尸壳、
 * 溺尸 → 怨渊溺尸、守卫者 → 怨骸守卫者、末影人 → 怨骸末影）；<b>表里没有对应关系
 * 的一律变成一阶怨骸爬噬者</b>——蜘蛛、苦力怕、骷髅、蠹虫、牛、羊、村民……都在这一列
 * （蠹虫本来对应怨蚀蠹虫，那只生物已按需求禁用，所以退回了兜底）。对应关系只写在
 * 这一张表里，加怪时改表即可。</p>
 *
 * <p><b>规则</b>（事件驱动，无任何每 tick 扫描）：</p>
 * <ul>
 *   <li>击杀者（{@code event.getSource().getEntity()}）必须是 {@code spd} 命名空间下的 {@link Mob}；</li>
 *   <li>受害者必须是<b>不属于</b> {@code spd} 命名空间的 {@link Mob}，且永远不包括玩家；</li>
 *   <li>转化产物会被打上 {@link #CONVERTED_TAG}，用于给"转化"这条链封顶：尸体周围
 *       {@value #CONVERSION_CAP_RADIUS} 格内的转化产物达到<b>当前难度</b>给的上限
 *       （{@link SpdDifficulty#nearbyConversionCap()}）时不再继续增殖——「超简单」档的上限是 0，
 *       等于把整条转化链关掉。</li>
 * </ul>
 *
 * <p><b>只数转化产物</b>：封顶统计的是打了标签的实体，而不是"附近所有模组生物"。这样自然刷出来的
 * 怪再多也不会把转化关掉（那是刷怪平衡该管的事），而刷怪场里一层层叠出来的转化怪仍然会被拦住，
 * 与 {@code GrudgeConversionEvents} 一开始想防的"实体无限叠加"是同一件事。</p>
 *
 * <p>掉落保持不变：本订阅者<b>不取消</b> {@link LivingDeathEvent}（该事件在原版 {@code LivingEntity#die}
 * 的最开头触发、早于 {@code dropAllDeathLoot}，一旦取消连掉落都会没有），受害者照常死亡并按原版掉落，
 * 感染生物只是“额外”从残骸里爬起来。</p>
 *
 * <p>事件在客户端也会触发一次（{@code LivingEntity#handleEntityEvent} 的死亡事件同样会调 {@code die}），
 * 因此入口处必须挡掉客户端，否则会在客户端凭空生成实体。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class GrudgeConversionEvents {

    /**
     * 兜底生物的阶数。
     *
     * <p>取 1（一阶），与 {@link GrudgeFleshChunkEntity} 里血肉碎块重新聚合时用的
     * {@code crawler.setTier(1)} 完全一致，不新造约定。</p>
     */
    private static final int CONVERTED_TIER = 1;

    /**
     * 转化产物的实体标签。
     *
     * <p>只用来回答"这片区域里已经转化出多少只了"——自然刷出来的模组生物不背这个标签，所以它们
     * 的数量不会影响转化是否继续。</p>
     */
    static final String CONVERTED_TAG = "spd_converted";

    /** 统计转化产物的半径（格）。 */
    private static final double CONVERSION_CAP_RADIUS = 32.0D;

    /**
     * 对应生物表：原版生物 → 本模组的"感染版"。
     *
     * <p>表里只写<b>确实有对应关系</b>的那些。判定用的是 {@link EntityType} 的同一性（注册表里
     * 每个类型只有一个实例），所以原版生物的每一种变体都要单独列出来。</p>
     */
    private static final Map<EntityType<?>, Supplier<? extends EntityType<?>>> COUNTERPARTS = buildCounterparts();

    private GrudgeConversionEvents() {
    }

    private static Map<EntityType<?>, Supplier<? extends EntityType<?>>> buildCounterparts() {
        Map<EntityType<?>, Supplier<? extends EntityType<?>>> counterparts = new HashMap<>();
        // 僵尸系：村民僵尸与僵尸猪灵也走怨骸僵尸——它们本就是同一套贴图/行为的变体。
        for (EntityType<?> zombie : List.of(EntityType.ZOMBIE, EntityType.ZOMBIE_VILLAGER, EntityType.ZOMBIFIED_PIGLIN)) {
            counterparts.put(zombie, Spd.MOLD_ZOMBIE);
        }
        counterparts.put(EntityType.HUSK, Spd.MOLD_HUSK);
        counterparts.put(EntityType.DROWNED, Spd.ABYSSAL_DROWNED);
        // 原版蠹虫本来对应怨蚀蠹虫，但那只生物已按需求禁用（见 AbyssalErodedSilverfishEntity#ENABLED），
        // 所以这里不给对应关系，被杀的蠹虫照"表里没有"的规则变成一阶怨骸爬噬者。
        for (EntityType<?> guardian : List.of(EntityType.GUARDIAN, EntityType.ELDER_GUARDIAN)) {
            counterparts.put(guardian, Spd.GRUDGE_GUARDIAN);
        }
        // 怨骸末影在代码里就是"被液态金属与怨恨吞掉的末影人"（见 GrievewraithEntity 的类注释），
        // 所以末影人是唯一一个对应到"更高级"个体的条目。
        counterparts.put(EntityType.ENDERMAN, Spd.GRIEVEWRAITH);
        return Map.copyOf(counterparts);
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !(victim instanceof Mob)) {
            return;
        }
        // 玩家永远不会被转化（玩家本就不是 Mob，这里再显式挡一次）。
        if (victim instanceof Player) {
            return;
        }
        // 同类不转化：本模组生物互相残杀不会产出感染生物，怨骸爬噬者自己也在这一列。
        if (SpdPrey.isSpdEntity(victim)) {
            return;
        }
        Entity killer = event.getSource().getEntity();
        if (killer == victim || !(killer instanceof Mob) || !SpdPrey.isSpdEntity(killer)) {
            return;
        }
        // 这里原本还会放一条「感染传染」的连线特效，把「A 感染了 B」讲清楚；
        // Photon2 特效已按需求整体移除，转化本身照旧。
        convert(victim);
    }

    /**
     * 把尸体转化成本模组的生物：有对应生物就长那一只，没有就从残骸里爬出一只一阶怨骸爬噬者。
     */
    private static void convert(LivingEntity victim) {
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        // 超简单档直接关掉整条转化链（上限 0），连"附近有多少只"都不用数。
        int cap = SpdDifficultyState.current().nearbyConversionCap();
        if (cap <= 0) {
            return;
        }
        // 附近已经堆满转化产物时不再继续增殖，避免刷怪场把实体数量无限叠高。
        if (countNearbyConversions(level, victim) >= cap) {
            return;
        }
        Mob converted = createConvertedMob(level, victim);
        if (converted == null) {
            return;
        }
        // 先打标签再入世界：EntityJoinLevelEvent（难度缩放）之后立刻就算得上"这一片已经有的转化产物"。
        converted.addTag(CONVERTED_TAG);
        level.addFreshEntity(converted);
        WorldInfectionData infection = WorldInfectionData.get(level);
        infection.record(level, victim.blockPosition(), InfectionEvidence.FIRST_CONVERSION);
        infection.changePressure(level, victim.blockPosition(), 5);
        playConversionFx(level, victim);
    }

    /** 数一数尸体周围已经有多少只转化产物（打了 {@link #CONVERTED_TAG} 的模组生物）。 */
    private static int countNearbyConversions(ServerLevel level, LivingEntity victim) {
        List<Mob> nearby = level.getEntitiesOfClass(
                Mob.class,
                victim.getBoundingBox().inflate(CONVERSION_CAP_RADIUS),
                mob -> mob.isAlive() && mob.getTags().contains(CONVERTED_TAG));
        return nearby.size();
    }

    /**
     * 按对应表造出转化产物；表里没有就退回一阶怨骸爬噬者。
     *
     * @return 已经摆好位置、但还没有进入世界的实体；造不出来时返回 {@code null}
     */
    @Nullable
    private static Mob createConvertedMob(ServerLevel level, LivingEntity victim) {
        Supplier<? extends EntityType<?>> counterpart = COUNTERPARTS.get(victim.getType());
        if (counterpart != null) {
            Mob mob = createAt(level, counterpart.get(), victim);
            if (mob != null) {
                // 怨骸末影按出生地选变种（水里 → 溺怨、恶地/沙漠 → 烬怨、其余 → 默认），
                // 转化出来的个体也走同一条规则，否则永远是默认变种。
                if (mob instanceof GrievewraithEntity wraith) {
                    wraith.assignVariantForSpawn(level, wraith.blockPosition());
                }
                return mob;
            }
        }
        if (createAt(level, Spd.GRUDGE_REMAINS_CRAWLER.get(), victim) instanceof GrudgeRemainsCrawlerEntity crawler) {
            crawler.setTier(CONVERTED_TIER);
            return crawler;
        }
        return null;
    }

    /** 造一只实体并摆到尸体位置上（与 {@code GrudgeFleshChunkEntity#aggregate} 的生成方式一致）。 */
    @Nullable
    private static Mob createAt(ServerLevel level, EntityType<?> type, LivingEntity victim) {
        Entity created = type.create(level);
        if (!(created instanceof Mob mob)) {
            return null;
        }
        mob.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
        mob.setYHeadRot(victim.getYRot());
        return mob;
    }

    /** 转化特效：沿用血肉碎块重新聚合时的那套粒子与音效，让“尸体里爬出感染生物”看得见。 */
    private static void playConversionFx(ServerLevel level, LivingEntity victim) {
        double x = victim.getX();
        double y = victim.getY() + 0.2D;
        double z = victim.getZ();
        level.sendParticles(ParticleTypes.SCULK_SOUL, x, y, z, 16, 0.3D, 0.3D, 0.3D, 0.02D);
        level.sendParticles(ParticleTypes.ASH, x, y, z, 24, 0.35D, 0.3D, 0.35D, 0.03D);
        level.playSound(null, x, y, z, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 0.9F, 0.8F);
    }
}
