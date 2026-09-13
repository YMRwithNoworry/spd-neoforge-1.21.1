package com.example.spd.entity;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 血肉碎块：怨骸爬噬者受击或死亡时甩出的小型血肉块。
 *
 * <p>它是“会重新长回来的尸体”：</p>
 * <ol>
 *   <li>被甩出后受重力影响，落地即静止，外观渲染成一小块 {@code spd:grudge_stigma}（临时怨渍块）；</li>
 *   <li>落地后每 {@link #POLLUTE_INTERVAL_TICKS} tick 试着把脚下地形污染成怨渍块；</li>
 *   <li>落地满 {@link #AGGREGATE_DELAY_TICKS} tick 仍未被清理 → 重新聚合成一只一阶怨骸爬噬者；</li>
 *   <li>清除方式只有两种：被火焰/岩浆烧掉，或玩家带着 {@code spd:purified}（净水）效果靠近。
 *       普通攻击打不散它。</li>
 * </ol>
 */
public final class GrudgeFleshChunkEntity extends Entity {

    private static final String NBT_LANDED = "SpdLandedTicks";

    /** 落地后多久重新聚合（5 秒）。 */
    private static final int AGGREGATE_DELAY_TICKS = 5 * 20;

    /** 污染地形与冒粒子的间隔。 */
    private static final int POLLUTE_INTERVAL_TICKS = 20;

    /** 净水效果的作用半径（格）。 */
    private static final float PURIFY_RADIUS = 6.0F;

    private static final double GRAVITY = 0.045D;
    private static final double HORIZONTAL_DRAG = 0.94D;
    private static final double BOUNCE = 0.3D;

    /** -1 表示还在空中；>= 0 表示已经落地并开始倒计时。 */
    private int landedTicks = -1;

    public GrudgeFleshChunkEntity(EntityType<? extends GrudgeFleshChunkEntity> entityType, Level level) {
        super(entityType, level);
    }

    /**
     * 是否还在空中（渲染器用它决定要不要加一点翻滚）。
     */
    public boolean isAirborne() {
        return this.landedTicks < 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains(NBT_LANDED)) {
            this.landedTicks = tag.getInt(NBT_LANDED);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt(NBT_LANDED, this.landedTicks);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.isNoGravity() && this.landedTicks < 0) {
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(motion.x * HORIZONTAL_DRAG, motion.y - GRAVITY, motion.z * HORIZONTAL_DRAG);
        } else {
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(motion.x * HORIZONTAL_DRAG, motion.y, motion.z * HORIZONTAL_DRAG);
        }

        this.move(MoverType.SELF, this.getDeltaMovement());

        if (this.onGround()) {
            if (this.landedTicks < 0) {
                this.landedTicks = 0;
                onLand();
            }
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(motion.x, Math.abs(motion.y) > 0.08D ? -motion.y * BOUNCE : 0.0D, motion.z);
        }

        if (this.level().isClientSide) {
            return;
        }
        if (this.landedTicks < 0) {
            return;
        }

        this.landedTicks++;

        // 火焰 / 岩浆清除。直接检测脚下的火与岩浆，不依赖原版的点燃时序，
        // 保证“丢进火里一定会被烧掉”这条规则在任何情况下都成立。
        if (this.isInLava() || this.level().getBlockState(this.blockPosition()).is(BlockTags.FIRE)) {
            destroy(false);
            return;
        }
        if (isPurified()) {
            destroy(true);
            return;
        }
        if (this.landedTicks % POLLUTE_INTERVAL_TICKS == 0) {
            polluteGround();
        }
        if (this.landedTicks >= AGGREGATE_DELAY_TICKS) {
            aggregate();
        }
    }

    /**
     * 只有火焰 / 岩浆能烧掉它；普通攻击打不散。
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved()) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_FIRE)) {
            destroy(false);
            return true;
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    private void onLand() {
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(
                    ParticleTypes.SQUID_INK,
                    this.getX(),
                    this.getY() + 0.15D,
                    this.getZ(),
                    8,
                    0.2D,
                    0.1D,
                    0.2D,
                    0.0D);
        }
        this.level()
                .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        SoundEvents.SLIME_BLOCK_BREAK,
                        SoundSource.HOSTILE,
                        0.5F,
                        0.8F);
    }

    /**
     * 把脚下可污染的地形方块替换成怨渍块。
     */
    private void polluteGround() {
        BlockPos below = this.blockPosition().below();
        BlockState state = this.level().getBlockState(below);
        if (canBePolluted(state)) {
            this.level().setBlockAndUpdate(below, Spd.GRUDGE_STIGMA.get().defaultBlockState());
        }
    }

    private static boolean canBePolluted(BlockState state) {
        Block block = state.getBlock();
        return block == Spd.BLIGHTGRIT.get()
                || block == Spd.GRUDGE_SOIL.get()
                || block == Blocks.GRAVEL
                || block == Blocks.SAND
                || block == Blocks.DIRT
                || block == Blocks.COARSE_DIRT
                || block == Blocks.CLAY;
    }

    /**
     * 附近是否有带着净水效果的玩家。
     *
     * <p>用 {@code getNearestPlayer} 遍历在线玩家列表，而不是 {@code getEntitiesOfClass} 的空间查询：
     * 后者每 tick 都要构造 AABB 并走实体分区索引，而这个碎块可能同时存在很多个。</p>
     */
    private boolean isPurified() {
        return this.level()
                        .getNearestPlayer(
                                this.getX(),
                                this.getY(),
                                this.getZ(),
                                PURIFY_RADIUS,
                                candidate -> candidate instanceof Player player
                                        && player.hasEffect(Spd.PURIFIED))
                != null;
    }

    /**
     * 重新聚合成一只一阶怨骸爬噬者。
     */
    private void aggregate() {
        GrudgeRemainsCrawlerEntity crawler = Spd.GRUDGE_REMAINS_CRAWLER.get().create(this.level());
        if (crawler != null) {
            crawler.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
            crawler.setTier(1);
            this.level().addFreshEntity(crawler);
        }
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(
                    ParticleTypes.ASH,
                    this.getX(),
                    this.getY() + 0.2D,
                    this.getZ(),
                    24,
                    0.35D,
                    0.3D,
                    0.35D,
                    0.03D);
            server.sendParticles(
                    ParticleTypes.SCULK_SOUL,
                    this.getX(),
                    this.getY() + 0.2D,
                    this.getZ(),
                    12,
                    0.3D,
                    0.3D,
                    0.3D,
                    0.02D);
        }
        this.level()
                .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        SoundEvents.SCULK_BLOCK_SPREAD,
                        SoundSource.HOSTILE,
                        1.0F,
                        0.8F);
        this.discard();
    }

    /**
     * 永久销毁碎块：{@code purified} 为 true 表示是净水清掉的（换一套粒子与音效）。
     */
    private void destroy(boolean purified) {
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(
                    purified ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.LARGE_SMOKE,
                    this.getX(),
                    this.getY() + 0.2D,
                    this.getZ(),
                    purified ? 16 : 10,
                    0.3D,
                    0.3D,
                    0.3D,
                    purified ? 0.02D : 0.01D);
        }
        this.level()
                .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        purified ? SoundEvents.BOTTLE_EMPTY : SoundEvents.FIRE_EXTINGUISH,
                        SoundSource.HOSTILE,
                        0.8F,
                        purified ? 1.2F : 0.7F);
        this.discard();
    }
}
