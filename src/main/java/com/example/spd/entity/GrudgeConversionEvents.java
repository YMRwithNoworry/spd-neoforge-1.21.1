package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.difficulty.SpdDifficultyState;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.infection.InfectionEvidence;
import com.example.spd.infection.WorldInfectionData;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** 将 SPD 生物击杀的模组外生物转化为怨骸爬噬者或高级个体。 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class GrudgeConversionEvents {
    /** 转化产物的标签，用于限制尸体附近的转化产物数量。 */
    static final String CONVERTED_TAG = "spd_converted";

    /** 统计转化产物的半径（格）。 */
    private static final double CONVERSION_CAP_RADIUS = 32.0D;
    private static final double HEALTH_PER_GESTATION = 5.0D;

    private GrudgeConversionEvents() {
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !(victim instanceof Mob) || victim instanceof Player) {
            return;
        }
        // SPD 生物之间的击杀不继续制造转化产物，避免感染群体无限自增。
        if (SpdPrey.isSpdEntity(victim)) {
            return;
        }
        Entity killer = event.getSource().getEntity();
        if (killer == victim || !(killer instanceof Mob source) || !SpdPrey.isSpdEntity(killer)) {
            return;
        }
        convert(victim, source);
    }

    /**
     * 按被害者最大生命值结算孕育能量。每 5 点生命值提供 1 点能量，3 点能量生成一个高级个体，
     * 剩余能量保留给一只新的爬噬者。
     */
    private static void convert(LivingEntity victim, Mob source) {
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        int cap = SpdDifficultyState.current().nearbyConversionCap();
        if (cap <= 0) {
            return;
        }
        int available = cap - countNearbyConversions(level, victim);
        if (available <= 0) {
            return;
        }

        long gestationPoints = Math.max(0L, (long) Math.floor(victim.getMaxHealth() / HEALTH_PER_GESTATION));
        long advancedWanted = gestationPoints / GrudgeRemainsCrawlerEntity.MAX_GESTATION;
        int spawned = 0;
        while (advancedWanted > 0 && spawned < available) {
            Mob evolved = GrudgeRemainsCrawlerEntity.createRandomEvolutionMob(level);
            if (evolved == null || !addConverted(level, evolved, victim, source, true)) {
                break;
            }
            advancedWanted--;
            spawned++;
        }

        long remainingPoints = gestationPoints - (long) spawned * GrudgeRemainsCrawlerEntity.MAX_GESTATION;
        if (spawned < available && (remainingPoints > 0 || gestationPoints == 0L)) {
            int gestation = (int) Math.min(
                    GrudgeRemainsCrawlerEntity.MAX_GESTATION - 1,
                    Math.max(0L, remainingPoints));
            GrudgeRemainsCrawlerEntity crawler = createCrawler(level, victim, gestation);
            if (crawler != null && addConverted(level, crawler, victim, source, false)) {
                spawned++;
            }
        }

        if (spawned == 0) {
            return;
        }
        WorldInfectionData infection = WorldInfectionData.get(level);
        infection.record(level, victim.blockPosition(), InfectionEvidence.FIRST_CONVERSION);
        playConversionFx(level, victim);
    }

    /** 数一数尸体周围已经有多少只转化产物。 */
    private static int countNearbyConversions(ServerLevel level, LivingEntity victim) {
        List<Mob> nearby = level.getEntitiesOfClass(
                Mob.class,
                victim.getBoundingBox().inflate(CONVERSION_CAP_RADIUS),
                mob -> mob.isAlive() && mob.getTags().contains(CONVERTED_TAG));
        return nearby.size();
    }

    @Nullable
    private static GrudgeRemainsCrawlerEntity createCrawler(ServerLevel level, LivingEntity victim, int gestation) {
        GrudgeRemainsCrawlerEntity crawler = Spd.GRUDGE_REMAINS_CRAWLER.get().create(level);
        if (crawler == null) {
            return null;
        }
        crawler.setGestation(gestation);
        return crawler;
    }

    /** 将一个转化产物放到尸体位置并加入世界。 */
    private static boolean addConverted(
            ServerLevel level, Mob converted, LivingEntity victim, Mob source, boolean finalizeSpawn) {
        converted.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
        converted.setYHeadRot(victim.getYRot());
        if (finalizeSpawn) {
            converted.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(victim.blockPosition()),
                    MobSpawnType.TRIGGERED,
                    null);
        }
        NewbornSummons.inheritAllegiance(source, converted);
        converted.addTag(CONVERTED_TAG);
        if (level.addFreshEntity(converted)) {
            return true;
        }
        converted.discard();
        return false;
    }

    /** 转化特效：沿用血肉碎块重新聚合时的粒子与音效。 */
    private static void playConversionFx(ServerLevel level, LivingEntity victim) {
        double x = victim.getX();
        double y = victim.getY() + 0.2D;
        double z = victim.getZ();
        level.sendParticles(ParticleTypes.SCULK_SOUL, x, y, z, 16, 0.3D, 0.3D, 0.3D, 0.02D);
        level.sendParticles(ParticleTypes.ASH, x, y, z, 24, 0.35D, 0.3D, 0.35D, 0.03D);
        level.playSound(null, x, y, z, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 0.9F, 0.8F);
    }
}
