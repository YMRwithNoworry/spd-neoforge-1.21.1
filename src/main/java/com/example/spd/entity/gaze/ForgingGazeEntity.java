package com.example.spd.entity.gaze;

import com.example.spd.infection.SpdEvolution;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class ForgingGazeEntity extends Monster implements GeoEntity {
    public enum Phase { FORGING, PRESSURE, DESPAIR }
    public enum Action {
        IDLE(0), HAMMER(32), HOOK(20), SHEARS(24), PRESS(60), TRIPLE(32), BEAM(20), STUN(80), RISE(100);
        public final int windup;
        Action(int ticks) { windup = ticks; }
    }
    private static final Action[] ACTIONS = Action.values();
    private static final EntityDataAccessor<Boolean> ARENA =
            SynchedEntityData.defineId(ForgingGazeEntity.class, EntityDataSerializers.BOOLEAN);
    private final ArenaShield shield = new ArenaShield();
    private static final EntityDataAccessor<Integer> ACTION = integer();
    private static final EntityDataAccessor<Integer> FLAGS = integer();
    private static final EntityDataAccessor<org.joml.Vector3f> AIM =
            SynchedEntityData.defineId(ForgingGazeEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<org.joml.Vector3f> SECOND =
            SynchedEntityData.defineId(ForgingGazeEntity.class, EntityDataSerializers.VECTOR3);
    public static final int WAVE_INTERVAL = 24;
    public static final int WAVE_TICKS = 61;
    public static final float WAVE_SPEED = .8F;
    public static final int MAX_WAVES = 3;
    private static final EntityDataAccessor<Long> WAVE_START =
            SynchedEntityData.defineId(ForgingGazeEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> WAVE_COUNT = integer();
    public static final byte SHOCK = 71;
    public int lastShock = -100;
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(ForgingGazeEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> ANGLE =
            SynchedEntityData.defineId(ForgingGazeEntity.class, EntityDataSerializers.FLOAT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("gaze.idle");
    private static EntityDataAccessor<Integer> integer() {
        return SynchedEntityData.defineId(ForgingGazeEntity.class, EntityDataSerializers.INT);
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final GazePart[] parts = GazePart.create(this);
    private final float[] crystals = {80, 80, 80, 80};
    private final float[] strain = new float[3];
    private final int[] disabled = new int[3];
    final GazeCombat combat = new GazeCombat(this);
    int exposed, overload, blink;

    public ForgingGazeEntity(EntityType<? extends ForgingGazeEntity> type, Level level) {
        super(type, level);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        setPersistenceRequired();
        setNoGravity(true);
        updateParts();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 900).add(Attributes.ARMOR, 16)
                .add(Attributes.ARMOR_TOUGHNESS, 10).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.MOVEMENT_SPEED, 0);
    }

    // 原版生命属性值上限为 1024。只在本实体上读取同步的未截断基础值。
    @Override
    public double getAttributeValue(Holder<Attribute> attribute) {
        if (attribute == Attributes.MAX_HEALTH) return getAttributeBaseValue(attribute) * SpdEvolution.multiplier(this);
        return super.getAttributeValue(attribute);
    }

    void scaleHealth(int players) {
        if (players == 0) return;
        float max = 900 + (players - 1) * 250;
        if (getAttributeBaseValue(Attributes.MAX_HEALTH) == max) return;
        float ratio = getHealth() / getMaxHealth();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(max);
        setHealth(getMaxHealth() * ratio);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ARENA, false);
        builder.define(WAVE_START, 0L).define(WAVE_COUNT, 0);
        builder.define(ACTION, 0).define(FLAGS, 0).define(START, 0L).define(ANGLE, 0F);
        builder.define(AIM, new org.joml.Vector3f()).define(SECOND, new org.joml.Vector3f());
    }

    @Override public boolean isMultipartEntity() { return true; }
    @Override public GazePart[] getParts() { return parts; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean startRiding(Entity other, boolean force) { return false; }
    @Override public void move(MoverType type, Vec3 delta) {}
    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(action() == Action.IDLE ? 14 : 52, 30, action() == Action.IDLE ? 14 : 52); }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }

    @Override
    public void setPos(double x, double y, double z) {
        super.setPos(x, y, z);
        if (parts != null) updateParts();
    }

    private void updateParts() {
        for (var part : parts) part.update();
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == SHOCK) lastShock = tickCount;
        else super.handleEntityEvent(event);
    }

    public boolean arenaBoss() { return entityData.get(ARENA); }

    public void emerge() {
        entityData.set(ARENA, true);
        begin(Action.RISE);
        updateParts();
    }

    public double riseOffset(float partial) {
        if (action() != Action.RISE) return 0;
        float t = elapsed() + partial;
        // 先探出工具臂，再撑起躯干，最后沉回地面。
        return -27 + 8 * smooth((t - 8) / 26) + 19.6 * smooth((t - 31) / 54) - .6 * smooth((t - 85) / 15);
    }

    static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    void aim(Vec3 first, Vec3 second) {
        // 传相对坐标，避免世界边缘的单精度误差。
        entityData.set(AIM, first.subtract(position()).toVector3f());
        entityData.set(SECOND, second.subtract(position()).toVector3f());
    }

    Vec3 aim(boolean second) {
        return new Vec3(entityData.get(second ? SECOND : AIM));
    }

    public Vec3 eye() { return parts[0].getBoundingBox().getCenter(); }
    public Vec3 orb() { return parts[1].getBoundingBox().getCenter(); }
    Vec3 tip(GazePart.Arm arm) {
        return position().add(arm.pose(this, 0).end());
    }
    public Phase phase() {
        float hp = getHealth() / getMaxHealth();
        return hp > .65F ? Phase.FORGING : hp > .30F ? Phase.PRESSURE : Phase.DESPAIR;
    }

    // 只同步成功释放的波列。蓄力被打断时不产生波，后续动作也不会截断已释放的波。
    void releaseWaves(int count) {
        entityData.set(WAVE_START, level().getGameTime());
        entityData.set(WAVE_COUNT, count);
    }

    public int waveAge(int index) {
        if (index >= entityData.get(WAVE_COUNT)) return -1;
        long age = level().getGameTime() - entityData.get(WAVE_START) - (long) index * WAVE_INTERVAL;
        return age >= 0 && age <= WAVE_TICKS ? (int) age : -1;
    }

    public Action action() { return ACTIONS[entityData.get(ACTION)]; }
    public Vec3 hammerImpact() { return position().add(aim(false)); }
    public int elapsed() { return (int) (level().getGameTime() - entityData.get(START)); }
    void begin(Action action) {
        entityData.set(ACTION, action.ordinal());
        entityData.set(START, level().getGameTime());
    }
    void restoreStun(int remaining) {
        begin(Action.STUN);
        entityData.set(START, level().getGameTime() - 80 + remaining);
    }

    public float headAngle() { return entityData.get(ANGLE); }
    void track(Vec3 point) {
        Vec3 delta = point.subtract(position());
        float wanted = (float) Math.atan2(delta.x, delta.z);
        float diff = Mth.wrapDegrees((wanted - headAngle()) * Mth.RAD_TO_DEG);
        entityData.set(ANGLE, headAngle() + Mth.clamp(diff, -1.6F, 1.6F) * Mth.DEG_TO_RAD);
        parts[0].update();
    }

    public boolean crystalAlive(int index) { return (entityData.get(FLAGS) & (1 << index)) == 0; }
    public int crystalCount() { return 4 - Integer.bitCount(entityData.get(FLAGS) & 15); }
    public boolean disabled(GazePart.Kind kind) { return (entityData.get(FLAGS) & (16 << (kind.ordinal() - 2))) != 0; }
    public boolean blinking() { return (entityData.get(FLAGS) & 128) != 0; }
    public boolean exposed() { return (entityData.get(FLAGS) & 256) != 0; }
    public boolean overloaded() { return (entityData.get(FLAGS) & 512) != 0; }

    void syncFlags() {
        int flags = (blink > 0 ? 128 : 0) | (exposed > 0 ? 256 : 0) | (overload > 0 ? 512 : 0);
        for (int i = 0; i < crystals.length; i++) if (crystals[i] <= 0) flags |= 1 << i;
        for (int i = 0; i < disabled.length; i++) if (disabled[i] > 0) flags |= 16 << i;
        entityData.set(FLAGS, flags);
    }

    public float armAngle(GazePart.Arm arm, float partial) {
        float side = (float) Math.signum(arm.root.x);
        if (disabled(arm.kind) || action() == Action.STUN) return -side * .32F;
        float time = elapsed() + partial;
        float sway = .035F * Mth.sin((level().getGameTime() % 120 + partial) * Mth.TWO_PI / 120 + arm.ordinal());
        if (action() == Action.RISE) return sway + side * (.54F * smooth(time / 28)
                - .95F * smooth((time - 30) / 27) + .41F * smooth((time - 68) / 32));
        boolean swinging = switch (action()) {
            case HAMMER -> arm.kind == GazePart.Kind.HAMMER;
            case TRIPLE -> arm.kind == GazePart.Kind.HAMMER
                    && (time < 43 || time >= 65) == (arm == GazePart.Arm.HIGH_HAMMER);
            case HOOK -> arm.kind == GazePart.Kind.HOOK;
            case SHEARS -> arm.kind == GazePart.Kind.SHEARS;
            default -> false;
        };
        if (!swinging) return sway;
        float until = action().windup - time;
        if (action() == Action.TRIPLE && time >= 43) until += time < 65 ? 22 : 44;
        float swing = until > 4 ? .19F * Math.min(1, time / 12)
                : until >= 0 ? -.56F + until * .1875F : -.56F * Math.max(0, 1 + until / 9);
        return sway + side * swing;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        if (level() instanceof ServerLevel server && !isNoAi()) {
            if (blink > 0) blink--;
            if (exposed > 0) exposed--;
            if (overload > 0) overload--;
            for (int i = 0; i < disabled.length; i++) if (disabled[i] > 0) disabled[i]--;
            syncFlags();
            boolean rising = action() == Action.RISE;
            combat.tick(server);
            if (arenaBoss() && action() != Action.RISE) {
                if (rising) ArenaShield.gather(server, this);
                shield.tick(server, this, rising);
            }
        }
        updateParts();
    }

    static float soften(float amount) {
        return amount <= 45 ? amount : 45 + (amount - 45) * .2F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (action() == Action.RISE && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurt(source, source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? amount : soften(amount));
    }

    boolean hit(GazePart part, DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || amount <= 0 || isInvulnerableTo(source)) return false;
        if (part.crystal >= 0) {
            int i = part.crystal;
            crystals[i] = Math.max(0, crystals[i] - amount);
            if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
                combat.recordHit(part.kind, player.getUUID());
            }
            Vec3 pos = part.getBoundingBox().getCenter();
            server.sendParticles(ParticleTypes.CRIT, pos.x, pos.y, pos.z, 15, .5, .7, .5, .1);
            playSound(SoundEvents.AMETHYST_BLOCK_HIT, 2, .7F);
            if (crystals[i] == 0) {
                if (action() == Action.PRESS && elapsed() < Action.PRESS.windup) exposed = 120;
                combat.stun();
                server.sendParticles(ParticleTypes.LAVA, pos.x, pos.y, pos.z, 40, .6, .8, .6, .1);
                playSound(SoundEvents.GLASS_BREAK, 4, .55F);
                syncFlags();
            }
            return true;
        }
        if (part.kind == GazePart.Kind.EYE && exposed == 0 && action() != Action.STUN
                && source.is(DamageTypeTags.IS_PROJECTILE) && (blink > 0 || random.nextFloat() < .12F)) {
            blink = 6;
            syncFlags();
            playSound(SoundEvents.SHIELD_BLOCK, 2, .65F);
            return false;
        }
        float factor = switch (part.kind) {
            case EYE -> exposed > 0 ? 2F : 1.5F;
            case ORB -> overload > 0 ? 1.8F : .8F;
            default -> 1F;
        };
        if (!hurt(source, amount * factor)) return false;
        if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            combat.recordHit(part.kind, player.getUUID());
        }
        int i = part.kind.ordinal() - GazePart.Kind.HAMMER.ordinal();
        if (i >= 0) {
            if (disabled[i] == 0 && (strain[i] += soften(amount)) >= 100) {
                strain[i] = 0;
                disabled[i] = 400;
                syncFlags();
                combat.interrupt(part.kind);
                playSound(SoundEvents.ANVIL_BREAK, 3, .55F);
            }
        }
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (combat != null) combat.close();
        super.remove(reason);
    }

    @Override
    public void die(DamageSource source) {
        combat.close();
        super.die(source);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("ArenaBoss", arenaBoss());
        for (int i = 0; i < crystals.length; i++) tag.putFloat("Garnet" + i, crystals[i]);
        for (int i = 0; i < disabled.length; i++) tag.putFloat("Strain" + i, strain[i]);
        tag.putIntArray("DisabledArms", disabled);
        tag.putFloat("GazeYaw", headAngle());
        tag.putInt("ExposedTicks", exposed);
        tag.putInt("OverloadTicks", overload);
        combat.save(tag);
        if (action() == Action.RISE) tag.putInt("RiseLeft", Math.max(0, 100 - elapsed()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(ARENA, tag.getBoolean("ArenaBoss") || tag.contains("RiseLeft"));
        for (int i = 0; i < crystals.length; i++) {
            if (tag.contains("Garnet" + i)) crystals[i] = tag.getFloat("Garnet" + i);
        }
        for (int i = 0; i < disabled.length; i++) strain[i] = tag.getFloat("Strain" + i);
        int[] timers = tag.getIntArray("DisabledArms");
        if (timers.length == disabled.length) System.arraycopy(timers, 0, disabled, 0, timers.length);
        entityData.set(ANGLE, tag.getFloat("GazeYaw"));
        exposed = tag.getInt("ExposedTicks");
        overload = tag.getInt("OverloadTicks");
        combat.load(tag);
        if (tag.getInt("RiseLeft") > 0) {
            begin(Action.RISE);
            entityData.set(START, level().getGameTime() - 100 + tag.getInt("RiseLeft"));
        }
        syncFlags();
        updateParts();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "smoke", 0, s -> s.setAndContinue(IDLE)));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
