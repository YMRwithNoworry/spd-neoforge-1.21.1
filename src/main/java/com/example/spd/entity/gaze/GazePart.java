package com.example.spd.entity.gaze;

import java.util.ArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** Coordinates below are in the supplied 30-block model, before the uniform 26/30 scale. */
public final class GazePart extends PartEntity<ForgingGazeEntity> {
    public static final float SCALE = 26F / 30F;
    public enum Kind { EYE, ORB, HAMMER, HOOK, SHEARS, CRYSTAL }

    public enum Arm {
        HIGH_HAMMER("Mallet_high", Kind.HAMMER, 1.9,20.4,-1.2, 3,24,-1.4, 5.4,28,-1.4),
        EAST_HAMMER("Mallet_east", Kind.HAMMER, 3.5,14.9,-1.9, 8,13.6,-1.6, 12.6,15.1,2.3),
        HIGH_HOOK("Crook_high", Kind.HOOK, -1.9,20.4,-.8, -3,24,-1.1, -7,27.3,1.2),
        WEST_HOOK("Crook_west", Kind.HOOK, -3.5,18.3,-1.3, -8.3,22,1.2, -12.4,22.1,3.1),
        REAR_HOOK("Crook_rear", Kind.HOOK, 3.5,19.3,0, 5.6,21.8,1.3, 6.6,24.4,1.6),
        HIGH_SHEARS("Shears_high", Kind.SHEARS, 3.4,19,-2.8, 8,20,-5, 10,24.6,-5.7),
        WEST_SHEARS("Shears_west", Kind.SHEARS, -3.6,14.8,-2, -8,14.8,-.7, -12,12.8,3.8),
        LOW_SHEARS("Shears_low", Kind.SHEARS, 3,12.2,-2.4, 7.7,9,-2.8, 10.4,4.6,-1);

        public final String bone;
        public final Kind kind;
        final Vec3 root, elbow, tip;

        Arm(String bone, Kind kind, double x, double y, double z, double a, double b, double c,
            double u, double v, double w) {
            this.bone = bone;
            this.kind = kind;
            root = new Vec3(x, y, z);
            elbow = new Vec3(a, b, c);
            tip = new Vec3(u, v, w);
        }
    }

    public final Kind kind;
    public final String name;
    public final int crystal;
    private final Arm arm;
    private final Vec3 point;
    private final EntityDimensions size;

    static GazePart[] create(ForgingGazeEntity boss) {
        var parts = new ArrayList<GazePart>();
        parts.add(new GazePart(boss, Kind.EYE, new Vec3(0, 15.9, 5), 5.9F, 5.9F, null, -1));
        parts.add(new GazePart(boss, Kind.ORB, new Vec3(0, 4.55, 10.65), 7.9F, 8.3F, null, -1));
        for (Arm arm : Arm.values()) {
            parts.add(new GazePart(boss, arm.kind, arm.tip, 3.6F, 4.2F, arm, -1));
            parts.add(new GazePart(boss, arm.kind, arm.elbow.lerp(arm.tip, .48), 3, 3, arm, -1));
            parts.add(new GazePart(boss, arm.kind, arm.elbow, 2.8F, 3, arm, -1));
            parts.add(new GazePart(boss, arm.kind, arm.root.lerp(arm.elbow, .48), 2.5F, 2.6F, arm, -1));
        }
        Vec3[] nodes = {new Vec3(-4.2,8.4,3.5), new Vec3(-5,3.5,1.1),
                new Vec3(5.3,3.5,-2.7), new Vec3(7.1,2.8,-6.8)};
        for (int i = 0; i < nodes.length; i++) {
            parts.add(new GazePart(boss, Kind.CRYSTAL, nodes[i], 2, 2.8F, null, i));
        }
        return parts.toArray(GazePart[]::new);
    }

    private GazePart(ForgingGazeEntity parent, Kind kind, Vec3 point, float width, float height, Arm arm, int crystal) {
        super(parent);
        this.kind = kind;
        name = switch (kind) {
            case EYE -> "eye_core";
            case ORB -> "orb_core";
            case CRYSTAL -> "red_crystal_" + crystal;
            default -> "tool_arms_" + arm.bone;
        };
        this.point = point;
        this.arm = arm;
        this.crystal = crystal;
        size = EntityDimensions.scalable(width * SCALE, height * SCALE);
        refreshDimensions();
    }

    void update() {
        var boss = getParent();
        Vec3 local = point;
        if (kind == Kind.EYE) local = local.yRot(boss.headAngle());
        if (arm != null) {
            // Vec3.zRot and the renderer use opposite rotation signs.
            local = point.subtract(arm.root).zRot(-boss.armAngle(arm, 0)).add(arm.root);
        }
        Vec3 target = boss.position().add(local.scale(SCALE));
        setOldPosAndRot();
        setPos(target.x, target.y - size.height() / 2, target.z);
    }

    @Override public boolean isPickable() {
        return getParent().isAlive() && (crystal < 0 || getParent().crystalAlive(crystal));
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        return isPickable() && !isInvulnerableTo(source) && getParent().hit(this, source, amount);
    }
    @Override public boolean is(Entity other) { return this == other || other == getParent(); }
    @Override public EntityDimensions getDimensions(Pose pose) { return size; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
