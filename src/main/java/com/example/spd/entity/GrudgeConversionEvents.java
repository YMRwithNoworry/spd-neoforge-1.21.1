package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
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
 *   <li>满足条件时<b>必定</b>转化，生成一阶（tier 1）怨骸爬噬者。</li>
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
        convert(victim);
    }

    /**
     * 在受害者（尸体）所在位置生成一只一阶怨骸爬噬者。
     */
    private static void convert(LivingEntity victim) {
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        GrudgeRemainsCrawlerEntity crawler = Spd.GRUDGE_REMAINS_CRAWLER.get().create(level);
        if (crawler == null) {
            return;
        }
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
