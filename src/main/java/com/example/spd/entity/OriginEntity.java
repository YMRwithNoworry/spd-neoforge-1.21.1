package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.DreamerCombat;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.weather.BloodRainGrowth;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 起始：空中巡游，仅靠尾钩攻击。猎物是不能操纵载体的乘客。 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class OriginEntity extends Monster implements GeoEntity {
    private static final TagKey<Biome> SPAWN_BIOMES = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "origin_spawns"));
    private static final ResourceKey<DamageType> TAIL_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "origin_tail"));
    private static final int PATROL_HEIGHT = 12;
    private static final int SEARCH_INTERVAL = 10;
    private static final int HUNT_TIMEOUT = 100;
    // 0.75 s is the contact pose; the release of the animation finishes at 1.5 s.
    private static final int LASH_CONTACT_TICK = 15;
    private static final int LASH_DURATION = 30;
    private static final int BLOCKED_RELEASE_TICKS = 12;
    private static final double HANG_DISTANCE = 2.5D;
    private static final String FLIGHT_CONTROLLER = "flight";
    private static final String LASH_TRIGGER = "tail_lash";
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.shadow_wing_serpent.fly");
    private static final RawAnimation LASH = RawAnimation.begin().thenPlay("animation.shadow_wing_serpent.tail_lash");
    private static final EntityDataAccessor<Boolean> LASHING = SynchedEntityData.defineId(
            OriginEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3f> TAIL_OFFSET = SynchedEntityData.defineId(
            OriginEntity.class, EntityDataSerializers.VECTOR3);

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    @Nullable private Vec3 waypoint;
    private Vec3 springVelocity = Vec3.ZERO;
    private int huntDeadline;
    private int nextHuntTick;
    private int lashTicks;
    private int heldTicks;
    private int blockedTicks;
    private boolean carryBlocked;

    public OriginEntity(EntityType<? extends OriginEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    public static boolean checkSpawnRules(EntityType<OriginEntity> type, ServerLevelAccessor level,
            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return checkSpawnRulesForSky(level, reason, pos);
    }

    static boolean checkSpawnRulesForSky(ServerLevelAccessor level, MobSpawnType reason, BlockPos pos) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (reason != MobSpawnType.NATURAL) return true;
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
        if (pos.getY() < surface - 32 || pos.getY() > surface || !level.getBiome(pos).is(SPAWN_BIOMES)) {
            return false;
        }
        // 普通地形只接受夜间地表采样，避免地下多个高度重复贡献空中刷怪机会。
        return BloodRainGrowth.isInfectedTerrain(level, pos)
                || (pos.getY() == surface && level.getLevel().isNight());
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        if (reason != MobSpawnType.NATURAL) return super.checkSpawnRules(level, reason);
        return placeInSky(this, level);
    }

    static boolean placeInSky(Monster mob, LevelAccessor level) {
        // NaturalSpawner samples at or below the surface. Lift an open-sky candidate before
        // obstruction checks, spawn bookkeeping and difficulty-spawn copies read its position.
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, mob.getBlockX(), mob.getBlockZ());
        BlockPos sky = BlockPos.containing(mob.getX(), surface + PATROL_HEIGHT, mob.getZ());
        if (sky.getY() + 3 >= level.getMaxBuildHeight() || !level.getBiome(sky).is(SPAWN_BIOMES)
                || !level.canSeeSky(sky)) return false;
        mob.moveTo(mob.getX(), sky.getY(), mob.getZ(), mob.getYRot(), 0.0F);
        return level.noCollision(mob);
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return 1;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LASHING, false);
        builder.define(TAIL_OFFSET, new Vector3f());
    }

    @Override
    protected void customServerAiStep() {
        if (lashTicks != 0) {
            tickLash();
        } else if (isVehicle() || !hunt()) {
            patrol();
        }
    }

    private boolean hunt() {
        LivingEntity target = getTarget();
        if (target == null && tickCount >= nextHuntTick && (tickCount + getId()) % SEARCH_INTERVAL == 0) {
            double range = getAttributeValue(Attributes.FOLLOW_RANGE);
            double nearest = range * range;
            for (LivingEntity candidate : level().getEntitiesOfClass(LivingEntity.class,
                    getBoundingBox().inflate(range), this::canHook)) {
                double distance = distanceToSqr(candidate);
                if (distance < nearest && getSensing().hasLineOfSight(candidate)) {
                    target = candidate;
                    nearest = distance;
                }
            }
            setTarget(target);
            huntDeadline = tickCount + HUNT_TIMEOUT;
        }
        if (target == null) return false;
        if (!canHook(target) || tickCount >= huntDeadline) {
            stopHunt();
            return false;
        }
        Vec3 approach = approachPoint(target);
        steer(approach, 0.68D, true);
        if (position().distanceToSqr(approach) <= 1.0D && getSensing().hasLineOfSight(target)) {
            lashTicks = 1;
            entityData.set(LASHING, true);
            triggerAnim(FLIGHT_CONTROLLER, LASH_TRIGGER);
        }
        return true;
    }

    private boolean canHook(LivingEntity target) {
        return !target.isPassenger() && target.level() == level() && !isAlliedTo(target)
                && (target instanceof Player player ? DreamerCombat.isAttackable(player, level()) : SpdPrey.isValidPrey(target));
    }

    private static Vec3 approachPoint(LivingEntity target) {
        // The modeled torso is ~0.9 blocks above the entity origin.
        return new Vec3(target.getX(), Math.max(target.getEyeY() + 1.6D, target.getY() + HANG_DISTANCE + 0.1D),
                target.getZ());
    }

    private void tickLash() {
        int elapsed = lashTicks++;
        LivingEntity target = getTarget();
        if (elapsed <= LASH_CONTACT_TICK && target != null && canHook(target)) {
            Vec3 approach = approachPoint(target);
            steer(approach, 0.42D, false);
            if (elapsed == LASH_CONTACT_TICK && position().distanceToSqr(approach) <= 2.25D
                    && getSensing().hasLineOfSight(target)
                    && canMovePassenger(target, hangingPosition()) && target.startRiding(this, true)) {
                hurtWithTail(target, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
                waypoint = null;
                setTarget(null);
            }
        } else {
            patrol();
        }
        if (elapsed >= LASH_DURATION) {
            lashTicks = 0;
            entityData.set(LASHING, false);
            stopHunt();
        }
    }

    private void stopHunt() {
        setTarget(null);
        nextHuntTick = tickCount + 40;
    }

    private void patrol() {
        if (waypoint == null || horizontalCollision || carryBlocked || position().distanceToSqr(waypoint) < 1.0D
                || (tickCount + getId()) % 80 == 0) {
            BlockPos column = blockPosition().offset(random.nextInt(21) - 10, 0, random.nextInt(21) - 10);
            if (!level().hasChunkAt(column)) column = blockPosition();
            int surface = level().getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ());
            double altitude = surface + PATROL_HEIGHT + random.nextInt(5) - 2;
            if (carryBlocked) altitude = Math.max(altitude, getY() + 3.0D);
            waypoint = new Vec3(column.getX() + 0.5D, Math.min(altitude, level().getMaxBuildHeight() - 3),
                    column.getZ() + 0.5D);
        }
        steer(waypoint, isVehicle() ? 0.27D : 0.23D, true);
    }

    private void steer(Vec3 destination, double speed, boolean turn) {
        Vec3 offset = destination.subtract(position());
        Vec3 desired = offset.scale(Math.min(0.35D, speed / Math.max(offset.length(), 1.0E-6D)));
        Vec3 motion = getDeltaMovement().lerp(desired, 0.26D);
        setDeltaMovement(motion);
        if (turn && motion.horizontalDistanceSqr() > 0.0025D) {
            float yaw = (float) (Mth.atan2(motion.z, motion.x) * Mth.RAD_TO_DEG) - 90.0F;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 12.0F));
            setYHeadRot(getYRot());
            setYBodyRot(getYRot());
        }
        float pitch = isVehicle() ? 0.0F : (float) (-motion.y * 45.0D);
        setXRot(Mth.approach(getXRot(), pitch, 4.0F));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive() || !(getFirstPassenger() instanceof LivingEntity victim)) return;
        if (!victim.isAlive() || victim.level() != level() || isNoAi()
                || victim instanceof Player player && !DreamerCombat.isAttackable(player, level())
                || (blockedTicks = carryBlocked ? blockedTicks + 1 : 0) >= BLOCKED_RELEASE_TICKS) {
            victim.stopRiding();
            return;
        }
        Vec3 offset = tailOffset();
        Vec3 lag = new Vec3(xo - getX(), (yo - getY()) * 0.35D, zo - getZ()).scale(1.7D);
        springVelocity = springVelocity.scale(0.66D).add(lag.subtract(offset).scale(0.23D));
        Vec3 next = offset.add(springVelocity);
        entityData.set(TAIL_OFFSET, new Vector3f((float) Mth.clamp(next.x, -0.65D, 0.65D),
                (float) Mth.clamp(next.y, -0.24D, 0.24D), (float) Mth.clamp(next.z, -0.65D, 0.65D)));
        if (++heldTicks == 1 && victim instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("hud.spd.origin_hooked"), true);
        }
        if (heldTicks % 20 == 0) hurtWithTail(victim, victim instanceof Player ? 3.0F : 6.0F);
    }

    private void hurtWithTail(LivingEntity victim, float amount) {
        var damageType = registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(TAIL_DAMAGE);
        victim.hurt(new DamageSource(damageType, this), amount);
    }

    public Vec3 tailOffset() {
        Vector3f offset = entityData.get(TAIL_OFFSET);
        return new Vec3(offset.x(), offset.y(), offset.z());
    }

    public boolean isLashing() {
        return entityData.get(LASHING);
    }

    private Vec3 hangingPosition() {
        return position().add(tailOffset()).add(0.0D, -HANG_DISTANCE, 0.0D);
    }

    private boolean canMovePassenger(Entity passenger, Vec3 destination) {
        AABB path = passenger.getBoundingBox().expandTowards(destination.subtract(passenger.position()));
        return !level().getBlockCollisions(passenger, path).iterator().hasNext();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        Vec3 destination = hangingPosition();
        carryBlocked = !canMovePassenger(passenger, destination);
        if (!carryBlocked) move.accept(passenger, destination.x, destination.y, destination.z);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide) {
            heldTicks = blockedTicks = 0;
            carryBlocked = false;
            springVelocity = Vec3.ZERO;
            entityData.set(TAIL_OFFSET, new Vector3f());
            stopHunt();
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return passenger.position();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!isAlive()) ejectPassengers();
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public float getPickRadius() {
        return getFirstPassenger() instanceof Player ? 1.25F : super.getPickRadius();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.0D, 1.5D, 3.0D);
    }

    @SubscribeEvent
    public static void preventSneakDismount(EntityMountEvent event) {
        if (event.isDismounting() && !event.getLevel().isClientSide
                && event.getEntityBeingMounted() instanceof OriginEntity origin && origin.isAlive()
                && !origin.isRemoved() && !origin.isNoAi() && origin.blockedTicks < BLOCKED_RELEASE_TICKS
                && event.getEntityMounting() instanceof Player player && player.isShiftKeyDown()
                && DreamerCombat.isAttackable(player, origin.level())) {
            event.setCanceled(true);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, FLIGHT_CONTROLLER, 2, state -> state.setAndContinue(FLY))
                .triggerableAnim(LASH_TRIGGER, LASH));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
