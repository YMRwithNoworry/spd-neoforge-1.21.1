package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class CloningChamber extends Mob implements GeoEntity {
    public enum Phase { IDLE, CHARGE, RELEASE }

    private static final List<Supplier<? extends EntityType<? extends Mob>>> POOL = List.of(
            Spd.MOLD_ZOMBIE, Spd.MOLD_HUSK, Spd.ABYSSAL_DROWNED, Spd.GRUDGE_GUARDIAN,
            Spd.ABYSSAL_ERODED_SILVERFISH, Spd.GRUDGE_REMAINS_CRAWLER, Spd.GRIEVEWRAITH,
            Spd.AWAKENED_GRIEVEWRAITH, Spd.CRIMSON_RIPPER, Spd.FORGE_SPAWN, Spd.SALT_SKELETON, Spd.SOLDIER);
    private static final EntityDataAccessor<Float> SHIELD =
            SynchedEntityData.defineId(CloningChamber.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(CloningChamber.class, EntityDataSerializers.INT);
    private static final Phase[] PHASES = Phase.values();
    private static final int RECHARGE = 120 * 20;
    private static final float MAX_SHIELD = 50;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private ChamberCycle cycle;
    private int progress;
    private boolean emitted;
    private int recharge;
    private float points = 150;

    public CloningChamber(EntityType<? extends CloningChamber> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ARMOR, 15)
                .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHIELD, MAX_SHIELD).define(PHASE, 0);
    }

    public float shield() {
        return entityData.get(SHIELD);
    }

    public Phase phase() {
        return PHASES[entityData.get(PHASE)];
    }

    Phase nextPhase() {
        if (progress >= 70 && level().getDifficulty() != Difficulty.PEACEFUL) return Phase.CHARGE;
        return progress < 10 && emitted ? Phase.RELEASE : Phase.IDLE;
    }

    void beginPhase(Phase phase) {
        entityData.set(PHASE, phase.ordinal());
        if (phase == Phase.RELEASE) playSound(SoundEvents.BEACON_ACTIVATE, .55F, 1.6F);
    }

    void advance() {
        if (++progress < 100) return;
        progress = 0;
        points += 5;
        emitted = false;
        var level = (ServerLevel) level();
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;
        for (int i = 0; i < 4 && points >= 3; i++) {
            if (spawnClone(level)) {
                points -= 3;
                emitted = true;
            }
        }
    }

    private boolean spawnClone(ServerLevel level) {
        var type = POOL.get(random.nextInt(POOL.size())).get();
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = random.nextDouble() * Math.TAU;
            double radius = 2.5 + random.nextDouble() * 3;
            var pos = BlockPos.containing(getX() + radius * Math.cos(angle), getY(), getZ() + radius * Math.sin(angle));
            if (!level.hasChunksAt(pos.offset(-1, -1, -1), pos.offset(1, 4, 1))
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            var box = type.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(pos));
            if (!level.getWorldBorder().isWithinBounds(box) || box.maxY > level.getMaxBuildHeight()
                    || !level.noCollision(box) || level.containsAnyLiquid(box)
                    || !level.getEntitiesOfClass(LivingEntity.class, box).isEmpty()) continue;
            var clone = type.create(level);
            if (clone == null) return false;
            clone.moveTo(pos, random.nextFloat() * 360, 0);
            clone.setData(Spd.CLONE_SOURCE, getUUID());
            clone.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.MOB_SUMMONED, null);
            return !clone.isSpawnCancelled() && level.noCollision(clone) && level.addFreshEntity(clone);
        }
        return false;
    }

    void recoverEnergy() {
        points += 1.5F;
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .6F, 1.4F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive() || !(level() instanceof ServerLevel level)) return;
        if (recharge > 0 && --recharge == 0) {
            entityData.set(SHIELD, MAX_SHIELD);
            playSound(SoundEvents.BEACON_POWER_SELECT, .7F, 1.4F);
        }
        if (cycle == null) cycle = new ChamberCycle(this);
        cycle.tick();
        if ((tickCount + getId()) % 20 == 0) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(12),
                    m -> m instanceof Enemy && !SpdPrey.isSpdEntity(m) && m.getTarget() == null)) {
                if (mob.canAttack(this) && mob.hasLineOfSight(this)) mob.setTarget(this);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (CloneEnergy.friendly(source.getEntity(), this)) return false;
        if (shield() <= 0 || source.is(DamageTypes.GENERIC_KILL)) return super.hurt(source, amount);
        if (level().isClientSide || !isAlive() || isInvulnerableTo(source) || amount <= 0) return false;
        float damage = CombatRules.getDamageAfterAbsorb(this, amount, source, 20, 0);
        float remaining = Math.max(0, shield() - damage);
        entityData.set(SHIELD, remaining);
        if (remaining == 0) {
            recharge = RECHARGE;
            playSound(SoundEvents.GLASS_BREAK, 1, .7F);
        } else {
            playSound(SoundEvents.AMETHYST_BLOCK_HIT, .6F, 1.3F);
        }
        return true;
    }

    @Override public void move(MoverType type, Vec3 delta) { setDeltaMovement(Vec3.ZERO); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canBeCollidedWith() { return isAlive(); }
    @Override public boolean startRiding(Entity entity, boolean force) { return false; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override
    public void remove(RemovalReason reason) {
        if (cycle != null) {
            cycle.stop();
            cycle = null;
        }
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("ClonePoints", points);
        tag.putFloat("Shield", shield());
        tag.putInt("Recharge", recharge);
        tag.putInt("Cycle", progress);
        tag.putBoolean("Emitted", emitted);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("ClonePoints")) points = tag.getFloat("ClonePoints");
        if (tag.contains("Shield")) entityData.set(SHIELD, tag.getFloat("Shield"));
        recharge = tag.getInt("Recharge");
        progress = tag.getInt("Cycle");
        emitted = tag.getBoolean("Emitted");
    }
}
