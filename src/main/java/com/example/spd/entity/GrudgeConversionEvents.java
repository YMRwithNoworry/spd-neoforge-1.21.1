package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultyState;
import com.example.spd.entity.ai.SpdPrey;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * 怨骸转化：本模组生物击杀<b>非本模组生物</b>时，在尸体位置额外长出一只怨骸爬噬者。
 *
 * <p>规则（事件驱动，无任何每 tick 扫描）：</p>
 * <ul>
 *   <li>击杀者（{@code event.getSource().getEntity()}）必须是 {@code spd} 命名空间下的 {@link Mob}；</li>
 *   <li>受害者必须是<b>不属于</b> {@code spd} 命名空间的 {@link Mob}，且永远不包括玩家；</li>
 *   <li>满足条件时转化，生成一阶（tier 1）怨骸爬噬者；但尸体周围 {@value #CRAWLER_CAP_RADIUS} 格内的
 *       爬噬者达到<b>当前难度</b>给的上限（{@link SpdDifficulty#nearbyCrawlerCap()}）时不再继续增殖
 *       ——「超简单」档的上限是 0，等于把整条转化链关掉。</li>
 * </ul>
 *
 * <p>掉落保持不变：本订阅者<b>不取消</b> {@link LivingDeathEvent}（该事件在原版 {@code LivingEntity#die}
 * 的最开头触发、早于 {@code dropAllDeathLoot}，一旦取消连掉落都会没有），受害者照常死亡并按原版掉落，
 * 爬噬者只是“额外”从残骸里爬起来。</p>
 *
 * <p>事件在客户端也会触发一次（{@code LivingEntity#handleEntityEvent} 的死亡事件同样会调 {@code die}），
 * 因此入口处必须挡掉客户端，否则会在客户端凭空生成实体。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class GrudgeConversionEvents {

    /**
     * 转化出来的爬噬者阶数。
     *
     * <p>取 1（一阶），与 {@link GrudgeFleshChunkEntity} 里血肉碎块重新聚合时用的
     * {@code crawler.setTier(1)} 完全一致，不新造约定。</p>
     */
    private static final int CONVERTED_TIER = 1;

    /**
     * 同一片区域最多允许多少只「转化出来的」爬噬者 —— 现在的值是<b>按难度</b>取的。
     *
     * <p>转化是无条件的：每一次模组怪击杀原版怪都会额外生成一只爬噬者。单个玩家在刷怪塔 /
     * 刷怪场附近停留时，这个规则会持续叠加实体，爬噬者又各自带着 507 格残骸搜索与融合查询，
     * 很容易把区块 TPS 拉低。所以给附近的爬噬者数量封顶：普通战斗（尸体附近没有成群爬噬者）
     * 完全不受影响，只有已经堆到上限的区域才停止继续增殖。上限本身写在各档的
     * {@link SpdDifficulty#nearbyCrawlerCap()} 里，从超简单的 0（整条链关掉）到最难档的 64。</p>
     */
    private static int maxNearbyCrawlers() {
        return SpdDifficultyState.current().nearbyCrawlerCap();
    }

    /** 统计附近爬噬者的半径（格）。 */
    private static final double CRAWLER_CAP_RADIUS = 32.0D;

    private GrudgeConversionEvents() {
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
        // 同类不转化：本模组生物互相残杀不会产出爬噬者，怨骸爬噬者自己也在这一列。
        if (SpdPrey.isSpdEntity(victim)) {
            return;
        }
        Entity killer = event.getSource().getEntity();
        if (killer == victim || !(killer instanceof Mob) || !SpdPrey.isSpdEntity(killer)) {
            return;
        }
        // 「感染传染」：攻击者 → 受害者 的一条感染流，先把「A 感染了 B」讲清楚，
        // 紧接着 B 才真的变成怨骸爬噬者。
        var killerMob = (Mob) killer;
        com.example.spd.vfx.SpdVfxTriggers.castBetween(
                killerMob,
                com.example.spd.vfx.SpdVfxTriggers.INFECTION_CHAIN,
                killerMob.position().add(0.0, killerMob.getBbHeight() * 0.5, 0.0),
                victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0),
                1.0F);
        convert(victim);
    }

    /**
     * 在受害者（尸体）所在位置生成一只一阶怨骸爬噬者。
     */
    private static void convert(LivingEntity victim) {
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        // 超简单档直接关掉整条转化链（上限 0），连"附近有多少只"都不用数。
        int cap = maxNearbyCrawlers();
        if (cap <= 0) {
            return;
        }
        // 附近已经堆满爬噬者时不再继续增殖，避免刷怪场把实体数量无限叠高。
        List<GrudgeRemainsCrawlerEntity> nearby = level.getEntitiesOfClass(
                GrudgeRemainsCrawlerEntity.class,
                victim.getBoundingBox().inflate(CRAWLER_CAP_RADIUS),
                GrudgeRemainsCrawlerEntity::isAlive);
        if (nearby.size() >= cap) {
            return;
        }
        GrudgeRemainsCrawlerEntity crawler = Spd.GRUDGE_REMAINS_CRAWLER.get().create(level);
        if (crawler == null) {
            return;
        }
        // 「伪装爆裂」：受害者看起来还是一只普通动物，直到它从内部被打开。
        // 这是整条感染链里反差最强的一刻，放在转化发生的位置。
        com.example.spd.vfx.SpdVfxTriggers.castAt(
                victim, com.example.spd.vfx.SpdVfxTriggers.MIMIC_BURST,
                victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0),
                new net.minecraft.world.phys.Vec3(0, 0, 1), 1.0F);
        // 与 GrudgeFleshChunkEntity#aggregate 的生成方式保持一致（moveTo + setTier + addFreshEntity）。
        crawler.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
        crawler.setTier(CONVERTED_TIER);
        level.addFreshEntity(crawler);
        playConversionFx(level, victim);
    }

    /** 转化特效：沿用血肉碎块重新聚合时的那套粒子与音效，让“尸体里爬出爬噬者”看得见。 */
    private static void playConversionFx(ServerLevel level, LivingEntity victim) {
        double x = victim.getX();
        double y = victim.getY() + 0.2D;
        double z = victim.getZ();
        level.sendParticles(ParticleTypes.SCULK_SOUL, x, y, z, 16, 0.3D, 0.3D, 0.3D, 0.02D);
        level.sendParticles(ParticleTypes.ASH, x, y, z, 24, 0.35D, 0.3D, 0.35D, 0.03D);
        level.playSound(null, x, y, z, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 0.9F, 0.8F);
    }
}
