package com.example.spd.compat.spore;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class MatriarchAttackGoal extends Goal {
    private static final int SEARCH_RANGE = 40;
    private static final int STRIKE_RANGE = 40;
    private static final int PURSUIT_RANGE = 64;
    private static final ResourceLocation MATRIARCH = ResourceLocation.parse("spore:matriarch");
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.68F, 0.02F, 0.04F), 1.3F);
    private static final Map<Mob, Anatomy> ANATOMY = new WeakHashMap<>();
    private final Mob mob;
    private Mob boss;
    private Anatomy anatomy;
    private long nextSearch;
    private long nextAttack;
    private long nextMove;

    private MatriarchAttackGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Monster mob
                && SpdPrey.isSpdEntity(mob) && ModList.get().isLoaded("spore")
                && mob.goalSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal() instanceof MatriarchAttackGoal)) {
            mob.goalSelector.addGoal(-1, new MatriarchAttackGoal(mob));
        }
    }

    @Override
    public boolean canUse() {
        long now = mob.level().getGameTime();
        if (now < nextSearch) return false;
        nextSearch = now + 20;
        boss = mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(SEARCH_RANGE),
                target -> MATRIARCH.equals(BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()))
                        && target.isAlive() && mob.canAttack(target) && mob.distanceToSqr(target) <= SEARCH_RANGE * SEARCH_RANGE)
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        if (boss == null) return false;
        anatomy = ANATOMY.computeIfAbsent(boss, Anatomy::read);
        return anatomy != Anatomy.UNKNOWN;
    }

    @Override
    public boolean canContinueToUse() {
        return boss.isAlive() && mob.canAttack(boss) && mob.distanceToSqr(boss) <= PURSUIT_RANGE * PURSUIT_RANGE
                && anatomy != Anatomy.UNKNOWN;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        if (mob.getTarget() == boss) mob.setTarget(null);
        boss = null;
        anatomy = null;
    }

    @Override
    public void tick() {
        double follow = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        if (mob.getTarget() != boss && mob.distanceToSqr(boss) <= follow * follow) {
            mob.setTarget(boss);
        }
        ServerLevel level = (ServerLevel) mob.level();
        long now = level.getGameTime();
        if (now >= nextMove) {
            nextMove = now + 10;
            if (mob.distanceToSqr(boss) > 18 * 18) approach();
            else mob.getNavigation().stop();
        }
        if (now < nextAttack) return;
        Entity part;
        try {
            part = anatomy.select(boss, mob.getEyePosition());
        } catch (ReflectiveOperationException ex) {
            Spd.LOGGER.warn("Spore matriarch state unavailable", ex);
            anatomy = Anatomy.UNKNOWN;
            ANATOMY.put(boss, anatomy);
            return;
        }
        if (part == null) {
            nextAttack = now + 4;
            return;
        }
        Vec3 from = mob.getEyePosition();
        Vec3 to = part.getBoundingBox().getCenter();
        mob.getLookControl().setLookAt(to.x, to.y, to.z, 90, 90);
        if (from.distanceToSqr(to) > STRIKE_RANGE * STRIKE_RANGE || level.clip(new ClipContext(from, to,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() != HitResult.Type.MISS) {
            approach();
            nextAttack = now + 10;
            return;
        }
        nextAttack = now + 20;
        // The cooling arms and exposed neck are high above melee reach. Strike the actual moving part.
        mob.swing(InteractionHand.MAIN_HAND);
        for (int i = 1; i <= 12; i++) {
            Vec3 p = from.lerp(to, i / 12.0);
            level.sendParticles(BLOOD, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0);
        }
        part.hurt(mob.damageSources().mobAttack(mob), (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    private void approach() {
        // Short-follow-range mobs need an intermediate path after a knockback.
        Vec3 delta = boss.position().subtract(mob.position());
        Vec3 step = mob.position().add(delta.normalize().scale(Math.min(5, delta.length())));
        if (!mob.getNavigation().moveTo(step.x, step.y, step.z, 1.25)) {
            mob.getMoveControl().setWantedPosition(step.x, step.y, step.z, 1.25);
        }
    }

    // Only public Spore accessors are used. Cache indices, never the parts that retain their parent.
    private record Anatomy(Method opening, Method[] broken, int[] groups) {
        static final Anatomy UNKNOWN = new Anatomy(null, null, null);

        static Anatomy read(Mob boss) {
            try {
                Entity[] parts = boss.getParts();
                if (parts == null || parts.length == 0) return UNKNOWN;
                Method name = parts[0].getClass().getMethod("getNameId");
                Method[] broken = new Method[4];
                for (int i = 0; i < 4; i++) broken[i] = boss.getClass().getMethod("getSegment" + (i + 1) + "HPR");
                // Spore 2.2.1c: three arms per segment. Neck 3 and 4 share the last segment.
                // Positive indices identify arms, negative indices identify their exposed neck.
                int[] groups = new int[parts.length];
                int arms = 0, necks = 0;
                for (int i = 0; i < parts.length; i++) {
                    String id = (String) name.invoke(parts[i]);
                    if (id.matches("mainNeck[0-4]")) {
                        int segment = Math.min(4, 1 + Integer.parseInt(id.substring("mainNeck".length())));
                        groups[i] = -segment;
                        necks |= 1 << (segment - 1);
                    } else if (id.startsWith("c_tentacle")) {
                        int start = "c_tentacle".length();
                        int arm = Integer.parseInt(id.substring(start, id.indexOf('_', start)));
                        if (arm >= 1 && arm <= 12) {
                            groups[i] = 1 + (arm - 1) / 3;
                            arms |= 1 << (groups[i] - 1);
                        }
                    }
                }
                if (arms != 0b1111 || necks != 0b1111) return UNKNOWN;
                return new Anatomy(boss.getClass().getMethod("getHeatOpening"), broken, groups);
            } catch (ReflectiveOperationException | IllegalArgumentException | IndexOutOfBoundsException ex) {
                Spd.LOGGER.warn("Unsupported Spore matriarch parts", ex);
                return UNKNOWN;
            }
        }

        Entity select(Mob boss, Vec3 eye) throws ReflectiveOperationException {
            int mask = 0;
            for (int i = 0; i < 4; i++) if ((boolean) broken[i].invoke(boss)) mask |= 1 << i;
            boolean exposed = mask != 0 && (boolean) opening.invoke(boss);
            Entity[] parts = boss.getParts();
            if (parts == null || parts.length != groups.length) return null;
            Entity best = null;
            double nearest = Double.MAX_VALUE;
            for (int i = 0; i < groups.length; i++) {
                int group = groups[i];
                if (group == 0 || (group < 0) != exposed) continue;
                boolean severed = (mask & (1 << (Math.abs(group) - 1))) != 0;
                if (severed != exposed) continue;
                double distance = parts[i].distanceToSqr(eye);
                if (distance < nearest) {
                    nearest = distance;
                    best = parts[i];
                }
            }
            return best;
        }
    }
}
