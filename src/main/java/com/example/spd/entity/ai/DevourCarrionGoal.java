package com.example.spd.entity.ai;

import com.example.spd.Spd;
import com.example.spd.entity.GrudgeRemainsCrawlerEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 残骸趋性：主动爬向并吞噬「怨渍块」、「怨绒」与死亡生物的掉落物。
 *
 * <p>三类目标的优先级用距离加权表达：怨绒权重最高（距离乘 0.35），其次是任意掉落物与怨渍块。
 * 搜索有冷却，避免每 tick 扫描立方体。吞噬交由
 * {@link GrudgeRemainsCrawlerEntity#onDevour()} 处理（升阶 + 回血）。</p>
 */
public class DevourCarrionGoal extends Goal {

    /**
     * 两次搜索之间的间隔（tick）。
     *
     * <p>一次搜索要遍历 {@code (2r+1)³} 个方块位置（半径 8、垂直 ±1 时是 13×3×13 = 507 格），
     * 还要做一次物品实体查询。间隔从 20 提到 40 之后，单只爬噬者的搜索开销减半；再叠加下面
     * 按实体 id 做的相位错开，避免同一片区域的爬噬者挤在同一 tick 一起扫。</p>
     */
    private static final int SEARCH_INTERVAL_TICKS = 40;

    /** 进入该距离（平方，1.5 格）即视为够得着，可以吞噬。 */
    private static final double DEVOUR_DISTANCE_SQR = 2.25D;

    /** 怨绒的距离权重：越小越优先。 */
    private static final double FLEECE_PRIORITY_FACTOR = 0.35D;

    private final GrudgeRemainsCrawlerEntity crawler;
    private final double speedModifier;
    private final int horizontalRange;
    private final int verticalRange;

    @Nullable
    private BlockPos targetBlock;

    @Nullable
    private ItemEntity targetItem;

    public DevourCarrionGoal(
            GrudgeRemainsCrawlerEntity crawler, double speedModifier, int horizontalRange, int verticalRange) {
        this.crawler = crawler;
        this.speedModifier = speedModifier;
        this.horizontalRange = horizontalRange;
        this.verticalRange = verticalRange;
        this.setFlags(java.util.EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        // 有战斗目标时不去捡垃圾
        if (this.crawler.getTarget() != null) {
            return false;
        }
        // 相位错开：目标选择器本身已经按 (tickCount + id) 的奇偶每 2 tick 轮询一次，
        // 这里再用同一个组合对 SEARCH_INTERVAL_TICKS 取模，让每只爬噬者落在不同的 tick 上。
        if ((this.crawler.tickCount + this.crawler.getId()) % SEARCH_INTERVAL_TICKS != 0) {
            return false;
        }
        return findTarget();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.targetBlock != null) {
            return this.crawler.level().getBlockState(this.targetBlock).is(Spd.GRUDGE_STIGMA.get());
        }
        if (this.targetItem != null) {
            return this.targetItem.isAlive() && !this.targetItem.getItem().isEmpty();
        }
        return false;
    }

    @Override
    public void start() {
        moveToTarget();
    }

    @Override
    public void tick() {
        if (isWithinDevourRange()) {
            devour();
            return;
        }
        if (this.crawler.getNavigation().isDone()) {
            moveToTarget();
        }
    }

    @Override
    public void stop() {
        this.targetBlock = null;
        this.targetItem = null;
        this.crawler.getNavigation().stop();
    }

    /**
     * 在范围内挑一个最近的目标（怨绒加权更高）。
     */
    private boolean findTarget() {
        this.targetBlock = null;
        this.targetItem = null;

        Level level = this.crawler.level();
        BlockPos origin = this.crawler.blockPosition();
        double best = Double.MAX_VALUE;

        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-this.horizontalRange, -this.verticalRange, -this.horizontalRange),
                origin.offset(this.horizontalRange, this.verticalRange, this.horizontalRange))) {
            if (!level.getBlockState(pos).is(Spd.GRUDGE_STIGMA.get())) {
                continue;
            }
            double distance = this.crawler.distanceToSqr(Vec3.atCenterOf(pos));
            if (distance < best) {
                best = distance;
                this.targetBlock = pos.immutable();
            }
        }

        AABB area = this.crawler
                .getBoundingBox()
                .inflate(this.horizontalRange, this.verticalRange + 2.0D, this.horizontalRange);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) {
            if (item.getItem().isEmpty()) {
                continue;
            }
            double distance = this.crawler.distanceToSqr(item);
            if (item.getItem().is(Spd.GRUDGE_FLEECE.get())) {
                distance *= FLEECE_PRIORITY_FACTOR;
            }
            if (distance < best) {
                best = distance;
                this.targetItem = item;
                this.targetBlock = null;
            }
        }

        return this.targetBlock != null || this.targetItem != null;
    }

    private boolean isWithinDevourRange() {
        if (this.targetBlock != null) {
            return this.crawler.distanceToSqr(Vec3.atCenterOf(this.targetBlock)) <= DEVOUR_DISTANCE_SQR;
        }
        if (this.targetItem != null) {
            return this.crawler.distanceToSqr(this.targetItem) <= DEVOUR_DISTANCE_SQR;
        }
        return false;
    }

    private void moveToTarget() {
        if (this.targetBlock != null) {
            this.crawler
                    .getNavigation()
                    .moveTo(
                            this.targetBlock.getX() + 0.5D,
                            this.targetBlock.getY(),
                            this.targetBlock.getZ() + 0.5D,
                            this.speedModifier);
        } else if (this.targetItem != null) {
            this.crawler.getNavigation().moveTo(this.targetItem, this.speedModifier);
        }
    }

    private void devour() {
        if (this.targetBlock != null) {
            this.crawler.level().destroyBlock(this.targetBlock, false);
            this.targetBlock = null;
        } else if (this.targetItem != null) {
            this.targetItem.discard();
            this.targetItem = null;
        } else {
            return;
        }
        this.crawler.onDevour();
        stop();
    }
}
