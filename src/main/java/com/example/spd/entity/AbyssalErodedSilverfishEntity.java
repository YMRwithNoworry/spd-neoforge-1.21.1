package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.ClimbOnTopOfPowderSnowGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.EventHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class AbyssalErodedSilverfishEntity extends Silverfish implements GeoEntity {
    private static final int EROSION_INTERVAL_TICKS = 40;
    private static final int EROSION_RADIUS = 2;
    private static final int CYST_BLAST_RADIUS = 8;
    private static final int MAX_SWARM_SIZE = 64;
    /**
     * 两次爆囊之间的最短间隔（tick）。
     *
     * <p>{@link #detonateNearbyCysts()} 要扫 (2×8+1)³ = <b>4913</b> 格方块状态，是整个世界最贵的
     * 单次操作之一。原先每次受击都会扫一遍，而怨恨效果会让一群蠹虫在同一 tick 里互相打成一团
     * （受击事件成批触发），再加上每次爆囊还会增殖 1～2 只新蠹虫，很容易把 TPS 直接压下去。
     * 加 1 秒冷却后，单只蠹虫的爆囊频率被钉死在 1 次/秒；被扫到的孕怨蚀岩本来就已经被移除，
     * 所以重复扫描也扫不出新东西，实际表现几乎不变。</p>
     */
    private static final int DETONATE_COOLDOWN_TICKS = 20;
    private static final TagKey<Block> INFECTIOUS_BLOCKS = BlockTags.create(
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "infectious_blocks"));
    /** 可被侵蚀成孕怨蚀岩的方块：原版石头，以及感染群系的怨蚀岩与怨渊板岩。 */
    private static final TagKey<Block> ERODIBLE_BLOCKS = BlockTags.create(
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "erodible_blocks"));
    private static final RawAnimation MOVEMENT = RawAnimation.begin().thenLoop("ru dong");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlay("si wang");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    /** 上一次爆囊时的 {@code tickCount}，用冷却把 4913 格的扫描限流到 1 次/秒。 */
    private int lastDetonateTick = -DETONATE_COOLDOWN_TICKS;

    public AbyssalErodedSilverfishEntity(EntityType<? extends Silverfish> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Silverfish.createAttributes();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ClimbOnTopOfPowderSnowGoal(this, this.level()));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0D, false));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0D, 10));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        // 默认敌视一切非本模组生物（优先级 3，排在玩家之后）。
        this.targetSelector.addGoal(3, new SpdPreyTargetGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide
                && this.tickCount % EROSION_INTERVAL_TICKS == 0
                && EventHooks.canEntityGrief(this.level(), this)) {
            erodeNearbyStone();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide
                && this.tickCount - this.lastDetonateTick >= DETONATE_COOLDOWN_TICKS) {
            this.lastDetonateTick = this.tickCount;
            detonateNearbyCysts();
        }
        return hurt;
    }

    private void erodeNearbyStone() {
        BlockPos origin = blockPosition();
        RandomSource random = getRandom();
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos target = origin.offset(
                    random.nextInt(EROSION_RADIUS * 2 + 1) - EROSION_RADIUS,
                    random.nextInt(EROSION_RADIUS * 2 + 1) - EROSION_RADIUS,
                    random.nextInt(EROSION_RADIUS * 2 + 1) - EROSION_RADIUS);
            if (level().getBlockState(target).is(ERODIBLE_BLOCKS)) {
                level().setBlockAndUpdate(target, Spd.CYST.get().defaultBlockState());
                return;
            }
        }
    }

    private void detonateNearbyCysts() {
        BlockPos origin = blockPosition();
        RandomSource random = getRandom();
        int spawned = 0;
        boolean detonated = false;

        for (int x = -CYST_BLAST_RADIUS; x <= CYST_BLAST_RADIUS; x++) {
            for (int y = -CYST_BLAST_RADIUS; y <= CYST_BLAST_RADIUS; y++) {
                for (int z = -CYST_BLAST_RADIUS; z <= CYST_BLAST_RADIUS; z++) {
                    BlockPos cystPos = origin.offset(x, y, z);
                    BlockState cystState = level().getBlockState(cystPos);
                    if (!cystState.is(Spd.CYST.get())) {
                        continue;
                    }

                    detonated = true;
                    level().setBlock(cystPos, Blocks.AIR.defaultBlockState(), 3);
                    level().levelEvent(2001, cystPos, Block.getId(cystState));

                    int swarmCount = 1 + random.nextInt(2);
                    for (int i = 0; i < swarmCount && spawned < MAX_SWARM_SIZE; i++) {
                        AbyssalErodedSilverfishEntity swarmMember =
                                Spd.ABYSSAL_ERODED_SILVERFISH.get().create(level());
                        if (swarmMember == null) {
                            continue;
                        }
                        swarmMember.moveTo(
                                cystPos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.5D,
                                cystPos.getY() + 0.1D,
                                cystPos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.5D,
                                random.nextFloat() * 360.0F,
                                0.0F);
                        swarmMember.setDeltaMovement(
                                (random.nextDouble() - 0.5D) * 0.2D,
                                0.1D + random.nextDouble() * 0.15D,
                                (random.nextDouble() - 0.5D) * 0.2D);
                        level().addFreshEntity(swarmMember);
                        spawned++;
                    }
                }
            }
        }

        if (detonated) {
            level().playSound(
                    null,
                    origin,
                    SoundEvents.SILVERFISH_HURT,
                    SoundSource.HOSTILE,
                    1.5F,
                    1.8F);
            if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        ParticleTypes.POOF,
                        getX(),
                        getY() + 0.3D,
                        getZ(),
                        24,
                        1.5D,
                        1.0D,
                        1.5D,
                        0.08D);
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            if (this.isDeadOrDying()) {
                state.setAndContinue(DEATH);
            } else {
                state.setAndContinue(MOVEMENT);
            }
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    public static boolean checkSpawnRules(
            EntityType<AbyssalErodedSilverfishEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return level.getBlockState(pos.below()).is(INFECTIOUS_BLOCKS)
                && Monster.checkMonsterSpawnRules(entityType, level, spawnType, pos, random);
    }
}
