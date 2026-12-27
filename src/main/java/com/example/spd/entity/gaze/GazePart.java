package com.example.spd.entity.gaze;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import com.example.spd.entity.gaze.ForgingGazeEntity.Action;
import static com.example.spd.entity.gaze.ForgingGazeEntity.smooth;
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
        HIGH_HAMMER("Mallet_high", Kind.HAMMER, 1.9,20.4,-1.2, 3,24,-1.4, 5.4,28,-1.4, 3.9,26.6,-1.4),
        EAST_HAMMER("Mallet_east", Kind.HAMMER, 3.5,14.9,-1.9, 8,13.6,-1.6, 12.6,15.1,2.3, 11.2,14.1,2.3),
        HIGH_HOOK("Crook_high", Kind.HOOK, -1.9,20.4,-.8, -3,24,-1.1, -7,27.3,1.2, -5.8,27.7,1.2),
        WEST_HOOK("Crook_west", Kind.HOOK, -3.5,18.3,-1.3, -8.3,22,1.2, -12.4,22.1,3.1, -11.2,22,3.1),
        REAR_HOOK("Crook_rear", Kind.HOOK, 3.5,19.3,0, 5.6,21.8,1.3, 6.6,24.4,1.6, 6.5,22.9,1.6),
        HIGH_SHEARS("Shears_high", Kind.SHEARS, 3.4,19,-2.8, 8,20,-5, 10,24.6,-5.7, 10.2,23.9,-5.7),
        WEST_SHEARS("Shears_west", Kind.SHEARS, -3.6,14.8,-2, -8,14.8,-.7, -12,12.8,3.8, -11.6,13.2,3.7),
        LOW_SHEARS("Shears_low", Kind.SHEARS, 3,12.2,-2.4, 7.7,9,-2.8, 10.4,4.6,-1, 10.4,5.2,-1);

        public final String bone;
        public final Kind kind;
        final Vec3 root, elbow, tip, collar;

        Arm(String bone, Kind kind, double x, double y, double z, double a, double b, double c,
            double u, double v, double w, double cx, double cy, double cz) {
            this.bone = bone;
            this.kind = kind;
            root = new Vec3(x, y, z);
            elbow = new Vec3(a, b, c);
            tip = new Vec3(u, v, w);
            collar = new Vec3(cx, cy, cz);
        }

        Vec3 rotate(Vec3 point, float angle) {
            return point.subtract(root).zRot(-angle).add(root).scale(SCALE);
        }

        public record PosePath(Vec3 start, Vec3 rest, Vec3 end, double bend) {
            public Vec3 offset() { return end.subtract(rest); }
            public Vec3 curve(double u) {
                return start.lerp(start.add(offset()), u).add(0, 4 * u * (1 - u) * bend, 0);
            }
        }

        public PosePath pose(ForgingGazeEntity boss, float partial) {
            float angle = boss.armAngle(this, partial);
            Vec3 rest = rotate(tip, angle);
            Vec3 from = rotate(collar, angle);
            var action = boss.action();
            float t = boss.elapsed() + partial;
            // 两侧铁钩先扣住地面，躯干上升时锚点保持不动，左右依次松开。
            if (action == Action.RISE && (this == WEST_HOOK || this == REAR_HOOK)) {
                boolean west = this == WEST_HOOK;
                float reach = smooth((t - (west ? 17 : 23)) / 14)
                        * (1 - smooth((t - (west ? 68 : 75)) / 22));
                Vec3 anchor = new Vec3(west ? -10 : 10, .55 - boss.riseOffset(partial), west ? 7 : 5);
                Vec3 end = rest.lerp(anchor, reach);
                return new PosePath(from, rest, end, 2 * reach);
            }
            float hit = action.windup;
            Vec3 dest = boss.aim(this == REAR_HOOK);
            double arc = 0;
            if (kind == Kind.HAMMER && (action == Action.HAMMER || action == Action.TRIPLE)) {
                if (action == Action.TRIPLE) {
                    if ((t >= 33 && t < 41 && this == HIGH_HAMMER)
                            || (t >= 55 && t < 63 && this == EAST_HAMMER)) dest = boss.aim(true);
                    if (this == EAST_HAMMER) hit = 54;
                    else if (t > 44) hit = 76;
                } else dest = dest.add(this == EAST_HAMMER ? 1.25 : -1.25, 0, 0);
                dest = dest.add(0, 1, 0);
                arc = 8 * smooth((hit - t) / 7);
            } else if (kind == Kind.HOOK && action == Action.HOOK) {
                if (this == HIGH_HOOK) dest = dest.add(0, .8, 0);
            } else if (kind == Kind.SHEARS && action == Action.SHEARS) {
                double fan = this == HIGH_SHEARS ? 0 : this == LOW_SHEARS ? 1 : -1;
                Vec3 base = boss.orb().subtract(boss.position()).multiply(1, 0, 1);
                dest = base.add(dest.subtract(base).yRot((float) (fan * (.45 + .55 * smooth((24 - t) / 6)))));
            } else return new PosePath(from, rest, rest, 0);
            float duration = action == Action.TRIPLE ? 21 : action.windup;
            float reach = smooth((t - hit + duration) / duration) * (1 - smooth((t - hit) / 8));
            Vec3 end = rest.lerp(dest.add(0, arc, 0), reach);
            return new PosePath(from, rest, end, Math.min(4, end.distanceTo(rest) * .13));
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

    // 范围技能按母体去重，优先结算最靠近技能中心的实际部位。
    public static Collection<GazePart> closestParts(ServerLevel level, AABB bounds, Vec3 center,
                                                     double radius, boolean horizontal) {
        var hits = new HashMap<ForgingGazeEntity, GazePart>();
        for (GazePart part : level.getEntitiesOfClass(GazePart.class, bounds, GazePart::isPickable)) {
            double distance = part.rangeSqr(center, horizontal);
            if (distance > radius * radius) continue;
            GazePart previous = hits.get(part.getParent());
            if (previous == null || distance < previous.rangeSqr(center, horizontal)) {
                hits.put(part.getParent(), part);
            }
        }
        return hits.values();
    }

    private double rangeSqr(Vec3 center, boolean horizontal) {
        return getBoundingBox().distanceToSqr(horizontal ? new Vec3(center.x, getY(), center.z) : center);
    }

    void update() {
        var boss = getParent();
        Vec3 local = point;
        if (kind == Kind.EYE) local = local.yRot(boss.headAngle());
        if (arm != null) {
            var path = arm.pose(boss, 0);
            local = point == arm.tip ? path.end().scale(1 / SCALE)
                    : point.subtract(arm.root).zRot(-boss.armAngle(arm, 0)).add(arm.root);
            if (point != arm.tip && path.offset().lengthSqr() > 4) {
                double u = point == arm.elbow ? .4 : point.distanceToSqr(arm.tip) < arm.elbow.distanceToSqr(arm.tip) ? .75 : 0;
                if (u > 0) local = local.lerp(path.curve(u).scale(1 / SCALE), smooth((float) path.offset().length() / 7));
            }
        }
        Vec3 target = boss.position().add(local.scale(SCALE)).add(0, boss.riseOffset(0), 0);
        setOldPosAndRot();
        setPos(target.x, target.y - size.height() / 2, target.z);
    }

    @Override public boolean isPickable() {
        return !getParent().isRemoved() && getParent().action() != Action.RISE && getParent().isAlive() && (crystal < 0 || getParent().crystalAlive(crystal));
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
