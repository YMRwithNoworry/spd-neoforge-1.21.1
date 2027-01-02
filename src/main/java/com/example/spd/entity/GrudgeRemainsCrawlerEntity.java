package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.example.spd.entity.ai.FleeForeignCreaturesGoal;
import com.example.spd.entity.ai.SpdPrey;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 怨骸爬噬者：躲避威胁、寻找同类融合，并将孕育能量用于一次性飞扑。 */
public final class GrudgeRemainsCrawlerEntity extends Monster implements GeoEntity {
    public static final int MAX_GESTATION = 3;

    /** Legacy tier aliases kept for existing save migration and development commands. */
    public static final int MAX_TIER = MAX_GESTATION;
    public static final int BASE_HEALTH = 2;
    public static final int EVOLVED_RESISTANCE_TICKS = 0;
    public static final int EVOLVED_STRENGTH_TICKS = 0;
    public static final int EVOLVED_BUFF_AMPLIFIER = 0;

    private static final EntityDataAccessor<Integer> DATA_GESTATION =
            SynchedEntityData.defineId(GrudgeRemainsCrawlerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_FUSING =
            SynchedEntityData.defineId(GrudgeRemainsCrawlerEntity.class, EntityDataSerializers.BOOLEAN);

    private static final double MOVEMENT_SPEED = 0.10D;
    private static final double BASE_SCALE = 0.70D;
    private static final double SCALE_PER_GESTATION = 0.22D;
    private static final int FUSION_SEARCH_INTERVAL_TICKS = 20;
    static final int FUSION_DURATION_TICKS = 5 * 20;
    private static final double FUSION_RANGE = 2.1D;
    private static final double FUSION_SEEK_RANGE = 12.0D;
    private static final double FUSION_APPROACH_STOP_DISTANCE = 0.9D;
    private static final int FUSION_COOLDOWN_TICKS = 40;
    private static final double FLEE_TRIGGER_RANGE = 9.0D;
    private static final double FLEE_KEEP_DISTANCE = 15.0D;
    private static final double FLEE_SPEED = 1.45D;
    private static final double POUNCE_TRIGGER_RANGE = 12.0D;
    private static final double POUNCE_SPEED = 1.0D;
    private static final int POUNCE_DURATION_TICKS = 20;
    private static final int EVOLUTION_RETRY_INTERVAL_TICKS = 10;

    private static final String NBT_GESTATION = "SpdGestation";
    private static final String OLD_NBT_TIER = "SpdTier";
    private static final String OLD_NBT_FUSION_COUNT = "SpdFusionCount";
    private static final String NBT_EVOLUTION_PENDING = "SpdEvolutionPending";

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private int gestation;
    private int fusionCooldown;
    private int fusionTicksRemaining;
    private int pounceTicksRemaining;
    @Nullable
    private GrudgeRemainsCrawlerEntity fusionPartner;
    private int evolutionRetryTicks;
    private boolean pouncing;
    private boolean evolutionPending;
    @Nullable
    private UUID pounceTargetId;
    @Nullable
    private Vec3 pouncePreviousPosition;

    public GrudgeRemainsCrawlerEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_GESTATION, 0);
        builder.define(DATA_FUSING, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, BASE_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    public int getGestation() {
        return this.entityData.get(DATA_GESTATION);
    }

    public boolean isPouncing() {
        return this.pouncing;
    }

    public boolean isFusing() {
        return this.entityData.get(DATA_FUSING);
    }

    boolean isFusionTimerRunning() {
        return this.isFusing() && this.fusionTicksRemaining > 0;
    }

    private void setFusing(boolean fusing) {
        this.entityData.set(DATA_FUSING, fusing);
    }

    /** Legacy alias: each old tier maps to the corresponding gestation stage. */
    public int getTier() {
        return Math.min(MAX_TIER, getGestation() + 1);
    }

    public void setTier(int tier) {
        setGestation(Mth.clamp(tier - 1, 0, MAX_TIER - 1));
    }

    /** Legacy alias retained for existing diagnostics. */
    public int getFusionCount() {
        return getGestation();
    }

    public void setGestation(int value) {
        int clamped = Mth.clamp(value, 0, MAX_GESTATION);
        if (this.gestation == clamped && this.entityData.get(DATA_GESTATION) == clamped) {
            return;
        }
        this.gestation = clamped;
        this.entityData.set(DATA_GESTATION, clamped);
        this.refreshDimensions();
        if (clamped >= MAX_GESTATION && !this.level().isClientSide) {
            beginEvolution();
        }
    }

    @Override
    public float getScale() {
        return (float) (BASE_SCALE + SCALE_PER_GESTATION * getGestation());
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return NewbornSummons.isProtectedTarget(this, other) || super.isAlliedTo(other);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FusionApproachGoal(this));
        this.goalSelector.addGoal(
                2, new FleeForeignCreaturesGoal(this, FLEE_TRIGGER_RANGE, FLEE_KEEP_DISTANCE, FLEE_SPEED));
        this.goalSelector.addGoal(3, new PounceGoal(this));
        this.goalSelector.addGoal(4, new SeekFusionPartnerGoal(this));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 0.9D, 80));
    }

    @Override
    public void tick() {
        Vec3 previousPosition = this.pouncing ? this.position() : null;
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.fusionCooldown > 0) {
            this.fusionCooldown--;
        }

        if (this.evolutionPending) {
            tickEvolution();
            return;
        }

        if (this.isFusing()) {
            tickFusion();
            return;
        }

        if (this.pouncing) {
            this.pouncePreviousPosition = previousPosition;
            if (tryHitPounceTarget()) {
                return;
            }
            if (this.pounceTicksRemaining <= 0 || this.getDeltaMovement().horizontalDistanceSqr() < 0.0025D) {
                finishPounce();
            } else {
                this.pounceTicksRemaining--;
            }
        } else if (this.tickCount % 20 == 0) {
            SpdAdvancements.awardNearby(
                    this.level(), this.getX(), this.getY(), this.getZ(), 24.0D, SpdAdvancements.CRAWLER_SEEN);
        }

    }

    /** Kept for binary/source compatibility with the old carrion goal; feeding no longer changes this creature. */
    public void onDevour() {
        // Gestation now increases exclusively through fusion.
    }

    private boolean beginFusion(GrudgeRemainsCrawlerEntity partner) {
        if (!canBeginFusionWith(partner)) {
            return false;
        }

        this.fusionPartner = partner;
        partner.fusionPartner = this;
        this.fusionTicksRemaining = 0;
        partner.fusionTicksRemaining = 0;
        this.setFusing(true);
        partner.setFusing(true);
        this.getNavigation().stop();
        partner.getNavigation().stop();
        return true;
    }

    private boolean canBeginFusionWith(GrudgeRemainsCrawlerEntity partner) {
        return partner != this
                && hasData(Spd.CLONE_SOURCE) == partner.hasData(Spd.CLONE_SOURCE)
                && (!hasData(Spd.CLONE_SOURCE) || getData(Spd.CLONE_SOURCE).equals(partner.getData(Spd.CLONE_SOURCE)))
                && partner.isAlive()
                && partner.level() == this.level()
                && this.isAlive()
                && !this.isFusing()
                && !partner.isFusing()
                && this.fusionPartner == null
                && partner.fusionPartner == null
                && this.gestation < MAX_GESTATION
                && partner.gestation < MAX_GESTATION
                && !this.evolutionPending
                && !partner.evolutionPending
                && !this.pouncing
                && !partner.pouncing
                && this.fusionCooldown == 0
                && partner.fusionCooldown == 0
                && this.distanceToSqr(partner) <= FUSION_SEEK_RANGE * FUSION_SEEK_RANGE;
    }

    private void tickFusion() {
        GrudgeRemainsCrawlerEntity partner = this.fusionPartner;
        if (partner == null
                || !partner.isAlive()
                || partner.level() != this.level()
                || partner.fusionPartner != this
                || !partner.isFusing()
                || this.gestation >= MAX_GESTATION
                || partner.gestation >= MAX_GESTATION
                || this.pouncing
                || partner.pouncing
                || this.evolutionPending
                || partner.evolutionPending) {
            cancelFusionPair();
            return;
        }

        if (this.getUUID().compareTo(partner.getUUID()) > 0) {
            return;
        }

        if (this.distanceToSqr(partner) > FUSION_SEEK_RANGE * FUSION_SEEK_RANGE) {
            cancelFusionPair();
            return;
        }

        if (this.distanceToSqr(partner) > FUSION_RANGE * FUSION_RANGE) {
            this.fusionTicksRemaining = 0;
            partner.fusionTicksRemaining = 0;
            return;
        }

        if (this.fusionTicksRemaining <= 0) {
            this.fusionTicksRemaining = FUSION_DURATION_TICKS;
            partner.fusionTicksRemaining = FUSION_DURATION_TICKS;
            return;
        }

        this.fusionTicksRemaining--;
        partner.fusionTicksRemaining = this.fusionTicksRemaining;
        if (this.fusionTicksRemaining == 0) {
            completeFusion(partner);
        }
    }

    private void completeFusion(GrudgeRemainsCrawlerEntity partner) {
        if (!(this.level() instanceof ServerLevel server)) {
            cancelFusionPair();
            return;
        }

        GrudgeRemainsCrawlerEntity survivor = this.gestation > partner.gestation
                        || (this.gestation == partner.gestation
                                && this.getUUID().compareTo(partner.getUUID()) < 0)
                ? this
                : partner;
        GrudgeRemainsCrawlerEntity consumed = survivor == this ? partner : this;
        Vec3 midpoint = this.position().add(partner.position()).scale(0.5D);
        clearFusionState();
        partner.clearFusionState();
        survivor.getNavigation().stop();
        consumed.getNavigation().stop();
        survivor.moveTo(midpoint.x, midpoint.y, midpoint.z, survivor.getYRot(), 0.0F);
        survivor.fusionCooldown = FUSION_COOLDOWN_TICKS;
        consumed.fusionCooldown = FUSION_COOLDOWN_TICKS;
        NewbornSummons.inheritAllegiance(consumed, survivor);
        survivor.setGestation(survivor.gestation + 1);
        server.sendParticles(
                ParticleTypes.SCULK_SOUL,
                midpoint.x,
                midpoint.y + 0.25D,
                midpoint.z,
                18,
                0.35D,
                0.3D,
                0.35D,
                0.02D);
        server.playSound(null, BlockPos.containing(midpoint), SoundEvents.SCULK_BLOCK_SPREAD,
                SoundSource.HOSTILE, 0.8F, 0.8F);
        SpdAdvancements.awardNearby(
                server, midpoint.x, midpoint.y, midpoint.z, 32.0D, SpdAdvancements.CRAWLER_FUSION);
        if (survivor.gestation >= MAX_GESTATION) {
            SpdAdvancements.awardNearby(
                    server, midpoint.x, midpoint.y, midpoint.z, 32.0D, SpdAdvancements.CRAWLER_TIER3);
        }
        consumed.discard();
    }

    private void cancelFusionPair() {
        GrudgeRemainsCrawlerEntity partner = this.fusionPartner;
        this.fusionCooldown = Math.max(this.fusionCooldown, FUSION_COOLDOWN_TICKS);
        clearFusionState();
        if (partner != null && partner.fusionPartner == this) {
            partner.fusionCooldown = Math.max(partner.fusionCooldown, FUSION_COOLDOWN_TICKS);
            partner.clearFusionState();
        }
    }

    private void clearFusionState() {
        this.fusionPartner = null;
        this.fusionTicksRemaining = 0;
        this.setFusing(false);
        if (!this.isRemoved()) {
            this.getNavigation().stop();
        }
    }

    private boolean hasValidFusionPartner() {
        GrudgeRemainsCrawlerEntity partner = this.fusionPartner;
        return this.isFusing()
                && partner != null
                && partner.isAlive()
                && partner.level() == this.level()
                && partner.fusionPartner == this
                && partner.isFusing();
    }

    private void beginEvolution() {
        if (this.evolutionPending) {
            return;
        }
        this.evolutionPending = true;
        this.evolutionRetryTicks = 0;
        this.pouncing = false;
        this.pounceTargetId = null;
        this.pouncePreviousPosition = null;
        this.setNoAi(true);
        this.setInvulnerable(true);
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void tickEvolution() {
        if (this.evolutionRetryTicks > 0) {
            this.evolutionRetryTicks--;
            return;
        }
        this.evolutionRetryTicks = EVOLUTION_RETRY_INTERVAL_TICKS;
        if (!(this.level() instanceof ServerLevel server)) {
            return;
        }

        Mob evolved = createEvolvedMob(server);
        if (evolved == null) {
            return;
        }
        Vec3 origin = this.position();
        for (BlockPos offset : evolutionSpawnOffsets()) {
            double x = origin.x + offset.getX();
            double z = origin.z + offset.getZ();
            BlockPos spawnPos = BlockPos.containing(x, origin.y, z);
            evolved.moveTo(x, origin.y, z, this.getYRot(), 0.0F);
            evolved.finalizeSpawn(server, server.getCurrentDifficultyAt(spawnPos), MobSpawnType.TRIGGERED, null);
            if (server.noCollision(evolved)) {
                NewbornSummons.inheritAllegiance(this, evolved);
                if (hasData(Spd.CLONE_SOURCE)) evolved.setData(Spd.CLONE_SOURCE, getData(Spd.CLONE_SOURCE));
                if (server.addFreshEntity(evolved)) {
                    server.sendParticles(
                            ParticleTypes.SCULK_SOUL, origin.x, origin.y + 0.5D, origin.z,
                            48, 0.5D, 0.5D, 0.5D, 0.03D);
                    server.playSound(null, BlockPos.containing(origin), SoundEvents.WARDEN_EMERGE,
                            SoundSource.HOSTILE, 0.9F, 1.0F);
                    this.discard();
                    return;
                }
            }
        }
        evolved.discard();
    }

    private static List<BlockPos> evolutionSpawnOffsets() {
        List<BlockPos> offsets = new ArrayList<>(9);
        offsets.add(BlockPos.ZERO);
        offsets.add(new BlockPos(2, 0, 0));
        offsets.add(new BlockPos(-2, 0, 0));
        offsets.add(new BlockPos(0, 0, 2));
        offsets.add(new BlockPos(0, 0, -2));
        offsets.add(new BlockPos(2, 0, 2));
        offsets.add(new BlockPos(2, 0, -2));
        offsets.add(new BlockPos(-2, 0, 2));
        offsets.add(new BlockPos(-2, 0, -2));
        return offsets;
    }

    private static List<EntityType<? extends Mob>> evolutionTypesInternal() {
        List<EntityType<? extends Mob>> types = new ArrayList<>(2);
        EntityType<? extends Mob> wraith = Spd.GRIEVEWRAITH.get();
        EntityType<? extends Mob> ripper = Spd.CRIMSON_RIPPER.get();
        if (wraith != null) {
            types.add(wraith);
        }
        if (ripper != null) {
            types.add(ripper);
        }
        return List.copyOf(types);
    }

    public static List<EntityType<? extends Mob>> evolutionTypes() {
        return evolutionTypesInternal();
    }

    @Nullable
    static Mob createRandomEvolutionMob(ServerLevel level) {
        List<EntityType<? extends Mob>> types = evolutionTypesInternal();
        if (types.isEmpty()) {
            return null;
        }
        return types.get(level.getRandom().nextInt(types.size())).create(level);
    }

    @Nullable
    private Mob createEvolvedMob(ServerLevel level) {
        return createRandomEvolutionMob(level);
    }

    private boolean tryHitPounceTarget() {
        if (!(this.level() instanceof ServerLevel server)
                || this.pouncePreviousPosition == null
                || this.pounceTargetId == null) {
            return false;
        }
        AABB previousBox = this.getBoundingBox().move(
                this.pouncePreviousPosition.x - this.getX(),
                this.pouncePreviousPosition.y - this.getY(),
                this.pouncePreviousPosition.z - this.getZ());
        AABB sweptArea = previousBox.minmax(this.getBoundingBox()).inflate(0.25D);
        List<LivingEntity> hitTargets = server.getEntitiesOfClass(
                LivingEntity.class,
                sweptArea,
                target -> target.getUUID().equals(this.pounceTargetId)
                        && !isAlliedTo(target)
                        && SpdPrey.isForeignLivingEntity(target)
                        && (!(target instanceof Player player) || !player.isCreative()));
        if (hitTargets.isEmpty()) {
            return false;
        }

        LivingEntity target = hitTargets.get(0);
        Vec3 from = this.pouncePreviousPosition.add(0.0D, this.getBbHeight() * 0.5D, 0.0D);
        Vec3 to = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        HitResult obstruction = server.clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (obstruction.getType() != HitResult.Type.MISS) {
            finishPounce();
            return false;
        }

        CrawlerPounceDamage.hit(target, this);
        finishPounce();
        return true;
    }

    private void finishPounce() {
        if (!this.pouncing) {
            return;
        }
        this.pouncing = false;
        this.pounceTargetId = null;
        this.pouncePreviousPosition = null;
        this.pounceTicksRemaining = 0;
        this.setDeltaMovement(this.getDeltaMovement().scale(0.35D));
        this.discard();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(NBT_GESTATION, this.gestation);
        tag.putBoolean(NBT_EVOLUTION_PENDING, this.evolutionPending);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int savedGestation;
        if (tag.contains(NBT_GESTATION)) {
            savedGestation = tag.getInt(NBT_GESTATION);
        } else {
            int oldTierGestation = tag.contains(OLD_NBT_TIER) ? tag.getInt(OLD_NBT_TIER) - 1 : 0;
            int oldFusionGestation = tag.contains(OLD_NBT_FUSION_COUNT)
                    ? tag.getInt(OLD_NBT_FUSION_COUNT)
                    : 0;
            savedGestation = Math.max(oldTierGestation, oldFusionGestation);
            savedGestation = Math.min(savedGestation, MAX_GESTATION - 1);
        }
        this.gestation = Mth.clamp(savedGestation, 0, MAX_GESTATION);
        this.entityData.set(DATA_GESTATION, this.gestation);
        this.refreshDimensions();
        this.evolutionPending = tag.getBoolean(NBT_EVOLUTION_PENDING) || this.gestation >= MAX_GESTATION;
        if (this.evolutionPending) {
            beginEvolution();
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_GESTATION.equals(key)) {
            this.refreshDimensions();
        }
    }

    public static boolean checkSpawnRules(
            EntityType<GrudgeRemainsCrawlerEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return SpdSpawnRules.monsterSpawnRules(entityType, level, spawnType, pos, random);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        CrimsonCoreMotion.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    private static final class PounceGoal extends Goal {
        private final GrudgeRemainsCrawlerEntity crawler;
        @Nullable
        private LivingEntity target;

        private PounceGoal(GrudgeRemainsCrawlerEntity crawler) {
            this.crawler = crawler;
            this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.crawler.gestation <= 0 || this.crawler.evolutionPending || this.crawler.pouncing
                    || (this.crawler.tickCount + this.crawler.getId()) % 6 != 0
                    || !(this.crawler.level() instanceof ServerLevel server)) {
                return false;
            }
            AABB targetSearchBox = this.crawler.getBoundingBox().inflate(POUNCE_TRIGGER_RANGE);
            AABB threatSearchBox = this.crawler.getBoundingBox().inflate(
                    FLEE_TRIGGER_RANGE, 4.0D, FLEE_TRIGGER_RANGE);
            AABB searchBox = new AABB(
                    Math.min(targetSearchBox.minX, threatSearchBox.minX),
                    Math.min(targetSearchBox.minY, threatSearchBox.minY),
                    Math.min(targetSearchBox.minZ, threatSearchBox.minZ),
                    Math.max(targetSearchBox.maxX, threatSearchBox.maxX),
                    Math.max(targetSearchBox.maxY, threatSearchBox.maxY),
                    Math.max(targetSearchBox.maxZ, threatSearchBox.maxZ));

            this.target = null;
            double rangeSquared = POUNCE_TRIGGER_RANGE * POUNCE_TRIGGER_RANGE;
            double nearestDistance = rangeSquared;
            for (LivingEntity candidate : server.getEntitiesOfClass(
                    LivingEntity.class,
                    searchBox,
                    entity -> isValidTarget(entity)
                            || (!(entity instanceof Player)
                                    && threatSearchBox.intersects(entity.getBoundingBox())
                                    && SpdPrey.isHostileToCrawler(entity, this.crawler)))) {
                if (!(candidate instanceof Player)
                        && threatSearchBox.intersects(candidate.getBoundingBox())
                        && SpdPrey.isHostileToCrawler(candidate, this.crawler)) {
                    this.target = null;
                    return false;
                }
                if (!isValidTarget(candidate)) {
                    continue;
                }
                double distance = this.crawler.distanceToSqr(candidate);
                if (distance <= rangeSquared && (this.target == null || distance < nearestDistance)) {
                    nearestDistance = distance;
                    this.target = candidate;
                }
            }
            return this.target != null && this.crawler.hasLineOfSight(this.target);
        }
        private boolean isValidTarget(LivingEntity candidate) {
            return candidate != this.crawler
                    && !this.crawler.isAlliedTo(candidate)
                    && SpdPrey.isForeignLivingEntity(candidate)
                    && (!(candidate instanceof Player player) || !player.isCreative());
        }

        @Override
        public boolean canContinueToUse() {
            return this.crawler.pouncing && this.target != null && isValidTarget(this.target)
                    && this.crawler.pounceTicksRemaining > 0;
        }

        @Override
        public void start() {
            if (this.target == null) {
                return;
            }
            this.crawler.pouncing = true;
            this.crawler.pounceTargetId = this.target.getUUID();
            this.crawler.pounceTicksRemaining = POUNCE_DURATION_TICKS;
            this.crawler.pouncePreviousPosition = this.crawler.position();
            this.crawler.getNavigation().stop();
            this.crawler.lookAt(this.target, 360.0F, 360.0F);
            this.crawler.setOnGround(false);
            this.crawler.setDeltaMovement(new Vec3(0.0D, 0.32D, 0.0D));
            CrimsonCoreMotion.triggerPounce(this.crawler);
        }

        @Override
        public void tick() {
            if (this.target == null || !this.target.isAlive()) {
                this.crawler.finishPounce();
                return;
            }
            Vec3 delta = this.target.position().subtract(this.crawler.position());
            Vec3 horizontal = new Vec3(delta.x, 0.0D, delta.z);
            if (horizontal.lengthSqr() > 1.0E-5D) {
                horizontal = horizontal.normalize().scale(POUNCE_SPEED);
                this.crawler.setDeltaMovement(
                        horizontal.x,
                        this.crawler.getDeltaMovement().y,
                        horizontal.z);
            }
            this.crawler.lookAt(this.target, 360.0F, 360.0F);
        }

        @Override
        public void stop() {
            if (this.crawler.pouncing) {
                this.crawler.finishPounce();
            }
            this.target = null;
        }
    }

    private static final class FusionApproachGoal extends Goal {
        private final GrudgeRemainsCrawlerEntity crawler;
        private FusionApproachGoal(GrudgeRemainsCrawlerEntity crawler) {
            this.crawler = crawler;
            this.setFlags(java.util.EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.crawler.hasValidFusionPartner();
        }

        @Override
        public boolean canContinueToUse() {
            return this.crawler.hasValidFusionPartner();
        }

        @Override
        public void start() {
        }

        @Override
        public void tick() {
            GrudgeRemainsCrawlerEntity partner = this.crawler.fusionPartner;
            if (partner == null) {
                return;
            }

            if (this.crawler.distanceToSqr(partner)
                    <= FUSION_APPROACH_STOP_DISTANCE * FUSION_APPROACH_STOP_DISTANCE) {
                this.crawler.setDeltaMovement(this.crawler.getDeltaMovement().scale(0.5D));
                return;
            }

            this.crawler.getNavigation().stop();
            Vec3 towardPartner = partner.position().subtract(this.crawler.position());
            Vec3 horizontalDirection = new Vec3(towardPartner.x, 0.0D, towardPartner.z);
            if (horizontalDirection.lengthSqr() > 1.0E-5D) {
                Vec3 movement = horizontalDirection.normalize().scale(MOVEMENT_SPEED * 0.65D);
                Vec3 current = this.crawler.getDeltaMovement();
                this.crawler.setDeltaMovement(movement.x, current.y, movement.z);
            }
        }

        @Override
        public void stop() {
            this.crawler.getNavigation().stop();
        }
    }

    private static final class SeekFusionPartnerGoal extends Goal {
        private final GrudgeRemainsCrawlerEntity crawler;
        @Nullable
        private GrudgeRemainsCrawlerEntity partner;

        private SeekFusionPartnerGoal(GrudgeRemainsCrawlerEntity crawler) {
            this.crawler = crawler;
        }

        @Override
        public boolean canUse() {
            if (this.crawler.gestation >= MAX_GESTATION
                    || this.crawler.evolutionPending
                    || this.crawler.pouncing
                    || this.crawler.isFusing()
                    || this.crawler.fusionPartner != null
                    || this.crawler.fusionCooldown > 0
                    || (this.crawler.tickCount + this.crawler.getId()) % FUSION_SEARCH_INTERVAL_TICKS != 0) {
                return false;
            }

            List<GrudgeRemainsCrawlerEntity> partners = this.crawler.level().getEntitiesOfClass(
                    GrudgeRemainsCrawlerEntity.class,
                    this.crawler.getBoundingBox().inflate(FUSION_SEEK_RANGE),
                    other -> other != this.crawler
                            && other.isAlive()
                            && other.gestation < MAX_GESTATION
                            && !other.evolutionPending
                            && !other.pouncing
                            && !other.isFusing()
                            && other.fusionPartner == null
                            && other.fusionCooldown == 0
                            && NewbornSummons.canMerge(this.crawler, other)
                            && this.crawler.getUUID().compareTo(other.getUUID()) < 0);
            this.partner = partners.stream()
                    .min(java.util.Comparator.comparingDouble(this.crawler::distanceToSqr))
                    .orElse(null);
            return this.partner != null;
        }

        @Override
        public void start() {
            if (this.partner == null || !this.crawler.beginFusion(this.partner)) {
                this.partner = null;
            }
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void stop() {
            this.partner = null;
        }
    }

}
