package com.example.spd.entity.ai;

import com.example.spd.entity.GrudgeRemainsCrawlerEntity;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Flee from hostile entities near the crawler.
 *
 * <p>Players and hostile mobs are threats. Neutral mobs trigger fleeing only when they target or injure the crawler. A fertile crawler may pursue an eligible player unless another threat is nearby.</p>
 *
 * <p>Searches are staggered across ticks to avoid repeated nearby-entity queries. The escape path is recalculated only when navigation reaches its current destination.</p>
 */
public class FleeForeignCreaturesGoal extends Goal {

    /** 两次搜索之间的间隔（tick），用 {@code (tickCount + 实体 id)} 取模做相位错开。 */
    private static final int SEARCH_INTERVAL_TICKS = 10;

    /** 搜索盒的垂直半径（格）：地面怪不需要按横向半径做立方膨胀。 */
    private static final double SEARCH_VERTICAL_RANGE = 4.0D;

    /** 逃跑时一次朝远离威胁的方向走多远（格）。 */
    private static final double FLEE_DISTANCE = 10.0D;

    /** 方向抖动上限（弧度，±约 29°）：避免笔直跑进墙角后原地卡死。 */
    private static final float FLEE_DIRECTION_JITTER = 0.5F;

    /** 判定「完全重叠」的平方距离阈值（格²）。 */
    private static final double OVERLAP_EPSILON = 1.0E-4D;

    private final PathfinderMob mob;
    private final double searchRange;
    private final double keepDistance;
    private final double speedModifier;

    @Nullable
    private LivingEntity threat;

    /**
     * @param mob           执行逃跑的生物
     * @param searchRange   发现威胁的横向距离（格）
     * @param keepDistance  逃到该距离之外就不再逃（格），应当大于 {@code searchRange}
     * @param speedModifier 逃跑时的寻路速度倍率
     */
    public FleeForeignCreaturesGoal(PathfinderMob mob, double searchRange, double keepDistance, double speedModifier) {
        this.mob = mob;
        this.searchRange = searchRange;
        this.keepDistance = keepDistance;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        // 降频 + 相位错开：同 tick 刷出的一群爬噬者不会挤在一起查实体。
        if ((this.mob.tickCount + this.mob.getId()) % SEARCH_INTERVAL_TICKS != 0) {
            return false;
        }
        this.threat = findNearestThreat();
        return this.threat != null;
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity current = this.threat;
        return current != null
                && current.isAlive()
                && current.level() == this.mob.level()
                && this.mob.distanceToSqr(current) <= this.keepDistance * this.keepDistance;
    }

    @Override
    public void start() {
        if (this.threat != null) {
            fleeFrom(this.threat);
        }
    }

    @Override
    public void tick() {
        if (this.threat == null) {
            return;
        }
        // 只在走到落点之后再重算方向；中途保持现有路径，避免每 tick 跑一次 A*。
        if (this.mob.getNavigation().isDone()) {
            fleeFrom(this.threat);
        }
    }

    @Override
    public void stop() {
        this.threat = null;
        this.mob.getNavigation().stop();
    }

    private boolean shouldFleeFrom(LivingEntity candidate) {
        if (!SpdPrey.isHostileToCrawler(candidate, this.mob)) {
            return false;
        }
        if (!(this.mob instanceof GrudgeRemainsCrawlerEntity crawler)) {
            return true;
        }
        if (candidate instanceof Player player
                && crawler.getGestation() > 0
                && crawler.getLastHurtByMob() != player
                && !player.isCreative()) {
            return false;
        }
        return true;
    }

    @Nullable
    private LivingEntity findNearestThreat() {
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : this.mob
                .level()
                .getEntitiesOfClass(
                        LivingEntity.class,
                        this.mob.getBoundingBox().inflate(this.searchRange, SEARCH_VERTICAL_RANGE, this.searchRange),
                        candidate -> candidate != this.mob && shouldFleeFrom(candidate))) {
            double distance = this.mob.distanceToSqr(candidate);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }

    /** 朝远离威胁的方向跑一段：方向 = 自身 − 威胁，再叠一点随机抖动。 */
    private void fleeFrom(LivingEntity threat) {
        Vec3 away = this.mob.position().subtract(threat.position());
        Vec3 direction = new Vec3(away.x, 0.0D, away.z);
        if (direction.lengthSqr() < OVERLAP_EPSILON) {
            // 与威胁完全重叠（互相卡住）时没有「反方向」可算，随机挑一个再抖动。
            direction = new Vec3(1.0D, 0.0D, 0.0D).yRot(this.mob.getRandom().nextFloat() * Mth.TWO_PI);
        } else {
            direction = direction.normalize();
        }
        direction = direction.yRot((this.mob.getRandom().nextFloat() - 0.5F) * 2.0F * FLEE_DIRECTION_JITTER);
        Vec3 target = this.mob.position().add(direction.scale(FLEE_DISTANCE));
        this.mob.getNavigation().moveTo(target.x, target.y, target.z, this.speedModifier);
    }
}
