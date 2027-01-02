package com.example.spd.entity;

import com.example.spd.Spd;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class StrangeMosquitoEntity extends Mob implements GeoEntity {
    // DOWN is unused as a resting surface and marks free flight.
    private static final EntityDataAccessor<Direction> FACE = SynchedEntityData.defineId(
            StrangeMosquitoEntity.class, EntityDataSerializers.DIRECTION);
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.violet_stinger.fly");
    private static final RawAnimation LAND = RawAnimation.begin().thenPlay("animation.violet_stinger.land")
            .thenLoop("animation.violet_stinger.rest");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID owner;
    private Player visitor;
    private Vec3 lastPosition;
    private int stillTicks;
    private int nextRest;
    private int restUntil;
    private int approachUntil;
    private Vec3 destination;
    private BlockPos support;
    private Direction face;
    private boolean waiting;

    public StrangeMosquitoEntity(EntityType<? extends StrangeMosquitoEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        nextRest = 200 + random.nextInt(201);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.MOVEMENT_SPEED, .26);
    }

    @SubscribeEvent
    public static void morning(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || player.tickCount % 200 != 0 || player.isSpectator() || !player.isAlive()
                || level.getDayTime() % 24000 >= 3000 || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                || level.random.nextInt(3) != 0) return;
        double angle = level.random.nextDouble() * Math.TAU;
        int radius = 14 + level.random.nextInt(19);
        int x = player.getBlockX() + Mth.floor(Math.cos(angle) * radius);
        int z = player.getBlockZ() + Mth.floor(Math.sin(angle) * radius);
        if (!level.hasChunk(x >> 4, z >> 4)) return;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1;
        var pos = new BlockPos(x, y, z);
        if (level.isOutsideBuildHeight(pos) || !level.isEmptyBlock(pos) || !SpdSpawnRules.isInfectedBiome(level, pos)
                || !level.getWorldBorder().isWithinBounds(pos) || !level.canSeeSky(pos)
                || level.hasNearbyAlivePlayer(x + .5, y, z + .5, 10)
                || level.getEntitiesOfClass(StrangeMosquitoEntity.class, player.getBoundingBox().inflate(48)).size() >= 4) return;
        var mosquito = Spd.STRANGE_MOSQUITO.get().create(level);
        if (mosquito == null) return;
        mosquito.moveTo(x + .5, y, z + .5, level.random.nextFloat() * 360, 0);
        if (level.noCollision(mosquito)) level.addFreshEntity(mosquito);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACE, Direction.DOWN);
    }

    public Direction restingFace() {
        return entityData.get(FACE);
    }

    private static boolean food(ItemStack stack) {
        return stack.is(Items.HONEY_BOTTLE) || stack.is(Spd.PLANT_DEW.get());
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!food(stack) || (owner != null && !owner.equals(player.getUUID()))) {
            return super.mobInteract(player, hand);
        }
        if (level() instanceof ServerLevel server) {
            owner = player.getUUID();
            setPersistenceRequired();
            setVisitor(player);
            takeOff();
            if (!player.getAbilities().instabuild) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
            }
            playSound(SoundEvents.HONEY_DRINK, .65F, 1.5F);
            server.sendParticles(ParticleTypes.HEART, getX(), getY(1), getZ(), 4, .2, .15, .2, .02);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    private void setVisitor(Player player) {
        visitor = player;
        lastPosition = player == null ? null : player.position();
        stillTicks = 0;
    }

    private Player findVisitor() {
        if (owner != null) {
            Player player = level().getPlayerByUUID(owner);
            return player != null && player.isAlive() && !player.isSpectator() ? player : null;
        }
        Player closest = null;
        double best = Double.MAX_VALUE;
        for (var player : level().players()) {
            double distance = distanceToSqr(player);
            if (!player.isAlive() || player.isSpectator() || distance > 16 * 16) continue;
            boolean tempted = player.isHolding(StrangeMosquitoEntity::food);
            if (!tempted && distance > 10 * 10) continue;
            double score = distance + (tempted ? 0 : 256);
            if (score < best && hasLineOfSight(player)) {
                best = score;
                closest = player;
            }
        }
        return closest;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 10 == 1) {
            Player player = findVisitor();
            if (player != visitor) setVisitor(player);
        }
        if (visitor != null && (!visitor.isAlive() || visitor.isSpectator() || visitor.level() != level())) {
            setVisitor(null);
        }
        if (visitor != null) {
            if (visitor.position().distanceToSqr(lastPosition) > .01) {
                stillTicks = 0;
                lastPosition = visitor.position();
            } else stillTicks++;
        }
        boolean tempted = visitor != null && visitor.isHolding(StrangeMosquitoEntity::food);
        boolean shouldWait = visitor != null && !tempted && stillTicks >= 25;
        if (support != null) {
            boolean landed = restingFace() != Direction.DOWN;
            if (!validSupport() || waiting != shouldWait || (visitor != null && !waiting)
                    || hurtTime > 0 || tickCount >= (landed ? restUntil : approachUntil)) {
                takeOff();
            } else if (landed) {
                setDeltaMovement(Vec3.ZERO);
                if (waiting) turnToward(visitor.position().subtract(position()));
                return;
            } else {
                if (distanceToSqr(destination) < .012) {
                    setPos(destination);
                    setDeltaMovement(Vec3.ZERO);
                    entityData.set(FACE, face);
                    restUntil = tickCount + 100 + random.nextInt(101);
                } else flyTo(destination);
                return;
            }
        }
        if ((visitor == null && tickCount >= nextRest)
                || (shouldWait && tickCount % 10 == 0 && distanceToSqr(visitor) < 64)) {
            if (findRest(shouldWait)) return;
            nextRest = tickCount + 40;
        }
        if (visitor != null) {
            double angle = (tickCount + getId() * 17) * .058;
            Vec3 offset = tempted ? Vec3.directionFromRotation(0, visitor.getYRot()).scale(1.35)
                    : new Vec3(Math.sin(angle) * 2.3, .25 * Math.cos(angle * 2), Math.cos(angle) * 2.3);
            flyTo(visitor.position().add(0, 1, 0).add(offset));
        } else {
            if (destination == null || tickCount % 65 == 0 || horizontalCollision || verticalCollision) {
                int floor = level().getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
                double dy = Mth.clamp(floor + 1 + random.nextDouble() * 2 - getY(), -3, 1);
                destination = position().add(random.nextDouble() * 8 - 4, dy, random.nextDouble() * 8 - 4);
            }
            flyTo(destination);
        }
    }

    private void flyTo(Vec3 point) {
        Vec3 delta = point.subtract(position());
        double speed = owner != null && delta.lengthSqr() > 36 ? .43 : .24;
        Vec3 desired = delta.scale(Math.min(.3, speed / Math.max(.01, delta.length())));
        if (horizontalCollision && delta.horizontalDistanceSqr() > .1) desired = desired.add(0, .22, 0);
        setDeltaMovement(getDeltaMovement().lerp(desired, .35));
        if (visitor != null && (waiting || (distanceToSqr(visitor) < 5 && visitor.isHolding(StrangeMosquitoEntity::food)))) {
            turnToward(visitor.position().subtract(position()));
        } else {
            turnToward(delta);
        }
    }

    private void turnToward(Vec3 delta) {
        if (delta.horizontalDistanceSqr() > .01) {
            float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
            setYRot(Mth.approachDegrees(getYRot(), yaw, 18));
            setYHeadRot(getYRot());
            setYBodyRot(getYRot());
        }
    }

    private boolean findRest(boolean inFront) {
        Vec3 center = inFront ? visitor.position().add(Vec3.directionFromRotation(0, visitor.getYRot()).scale(3))
                : position();
        BlockPos start = BlockPos.containing(center);
        if (!inFront && random.nextBoolean()) {
            for (var dir : Direction.Plane.HORIZONTAL) {
                for (int i = 1; i <= 4; i++) {
                    BlockPos wall = start.relative(dir, i);
                    if (trySurface(wall, dir.getOpposite(), false)) return true;
                }
            }
        }
        for (int i = 0; i < 5; i++) {
            BlockPos column = i == 0 ? start : start.relative(Direction.from2DDataValue(i - 1));
            for (int down = -1; down <= 7; down++) {
                if (trySurface(column.below(down), Direction.UP, inFront)) return true;
            }
        }
        return false;
    }

    private boolean trySurface(BlockPos block, Direction normal, boolean inFront) {
        if (!level().hasChunkAt(block) || !level().getBlockState(block).isFaceSturdy(level(), block, normal)) return false;
        Vec3 point = normal == Direction.UP ? Vec3.atBottomCenterOf(block.above())
                : Vec3.atCenterOf(block).relative(normal, .81).add(0, -.325, 0);
        var box = getBoundingBox().move(point.subtract(position()));
        if (!level().noCollision(this, box) || level().containsAnyLiquid(box)) return false;
        support = block;
        face = normal;
        destination = point;
        waiting = inFront;
        approachUntil = tickCount + 80;
        return true;
    }

    private boolean validSupport() {
        return level().hasChunkAt(support) && level().getBlockState(support).isFaceSturdy(level(), support, face)
                && level().noCollision(this, getBoundingBox().move(destination.subtract(position())));
    }

    private void takeOff() {
        waiting = false;
        support = null;
        destination = null;
        entityData.set(FACE, Direction.DOWN);
        nextRest = tickCount + 200 + random.nextInt(201);
        setDeltaMovement(0, .12, 0);
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public void travel(Vec3 input) {
        if (isEffectiveAi()) move(MoverType.SELF, getDeltaMovement());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("FedBy", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        owner = tag.hasUUID("FedBy") ? tag.getUUID("FedBy") : null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "motion", 3, state ->
                state.setAndContinue(restingFace() == Direction.DOWN ? FLY : LAND)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
