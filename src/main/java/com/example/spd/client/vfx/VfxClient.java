package com.example.spd.client.vfx;

import com.example.spd.Spd;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 客户端技能演出编排器（client-only）。
 *
 * <p>服务端只说“谁、在哪里、朝哪、放了哪个技能、随机种子是多少”，客户端在这里把它翻译成一串
 * {@code .fx} 的播放与位置更新。这样网络包很小，视觉表现可以随便加而不动服务端。</p>
 *
 * <p>每一次释放是一个 {@link Run}：它按 {@link VfxSkill} 的编排表推进 tick，到点就放对应的特效，
 * 并且每 tick 把所有「跟随施法者」的特效重新定位——这就是“生物移动后特效不留在原地”的保证。</p>
 */
public final class VfxClient {

    /**
     * 正在演出的技能。
     *
     * <p>用 CopyOnWriteArrayList 而不是 ArrayList：单人模式里集成服务端会从<b>服务端线程</b>直接把
     * 本机播放请求打进来（见 {@code VfxClientSetup#handleSkill} 的跨线程说明），而渲染线程每 tick 都在
     * 遍历它。入口已经统一到主线程，这里再保一层，任何漏掉的跨线程调用也不会把客户端打崩。</p>
     */
    private static final List<Run> RUNS = new java.util.concurrent.CopyOnWriteArrayList<>();

    private VfxClient() {
    }

    /** 一次技能释放的上下文。 */
    public record Context(
            int casterId,
            @Nullable Entity caster,
            Vec3 origin,
            Vec3 direction,
            @Nullable Vec3 target,
            Vec3 ground,
            long seed,
            float power) {

        public Vec3 casterOr(Vec3 fallback) {
            return caster != null ? caster.position() : fallback;
        }
    }

    /**
     * 播放一个技能演出。
     *
     * @param skill 编排表
     * @param ctx   上下文（施法者、原点、方向、目标、随机种子）
     */
    public static void play(VfxSkill skill, Context ctx) {
        if (skill == null) {
            return;
        }
        if (VfxLayerConfig.debugLog()) {
            Spd.LOGGER.debug("[spd-vfx] 技能 {} 开始（{} tick，{} 条指令，seed={}）",
                    skill.id(), skill.durationTicks(), skill.cues().size(), ctx.seed());
        }
        RUNS.add(new Run(skill, ctx));
    }

    /**
     * 客户端每 tick 推进所有演出。
     *
     * <p>用 {@code removeIf} 而不是迭代器 + {@code it.remove()}：RUNS 现在是并发安全集合，
     * 它的迭代器是快照、<b>不支持移除</b>（实测会抛 UnsupportedOperationException 把客户端打崩）。</p>
     */
    public static void tick() {
        if (RUNS.isEmpty()) {
            return;
        }
        RUNS.removeIf(run -> !run.tick());
    }

    /** 退出世界时清空。 */
    public static void clear() {
        RUNS.clear();
    }

    /** 结束某个技能正在播放的所有特效（服务端下发 stop 事件时调用）。 */
    public static void stopSkill(String skillId, @Nullable Entity caster) {
        for (Run run : RUNS) {
            if (run.skill.id().equals(skillId)) {
                run.stopAll();
            }
        }
        RUNS.removeIf(run -> {
            if (run.skill.id().equals(skillId)) {
                run.stopAll();
                return true;
            }
            return false;
        });
    }

    /** 当前正在演出的技能（调试用）。 */
    public static List<String> activeSkills() {
        List<String> list = new ArrayList<>(RUNS.size());
        for (Run run : RUNS) {
            list.add(run.skill.id() + "@" + run.age + "t");
        }
        return list;
    }

    /** 一次技能释放。 */
    private static final class Run {
        private final VfxSkill skill;
        private final Context ctx;
        /** 每个 cue 当前正在播放的句柄（与 cue 下标一一对应）。 */
        private final VfxRuntime.Handle[] handles;
        private int age;

        private Run(VfxSkill skill, Context ctx) {
            this.skill = skill;
            this.ctx = ctx;
            this.handles = new VfxRuntime.Handle[skill.cues().size()];
        }

        /** @return 是否继续存活 */
        private boolean tick() {
            Level level = Minecraft.getInstance().level;
            if (level == null) {
                return false;
            }
            // 施法者还在时刷新上下文位置：这是“特效跟着生物走”的关键。
            Entity caster = ctx.caster();
            int index = 0;
            for (VfxSkill.Cue cue : skill.cues()) {
                if (cue.startTick() == age) {
                    startCue(level, cue, index);
                }
                updateCue(cue, index);
                index++;
            }
            age++;
            boolean anyAlive = age <= skill.durationTicks();
            for (VfxRuntime.Handle handle : handles) {
                if (handle != null && handle.isAlive()) {
                    anyAlive = true;
                    break;
                }
            }
            if (!anyAlive) {
                stopAll();
                return false;
            }
            if (age > skill.durationTicks() && !hasInfiniteCue()) {
                stopAll();
                return false;
            }
            if (caster != null && caster.isRemoved() && !hasInfiniteCue()) {
                stopAll();
                return false;
            }
            return true;
        }

        private boolean hasInfiniteCue() {
            for (VfxSkill.Cue cue : skill.cues()) {
                if (cue.infinite()) {
                    return true;
                }
            }
            return false;
        }

        private void startCue(Level level, VfxSkill.Cue cue, int index) {
            if (!VfxLayerConfig.isEnabled(cue.layer())) {
                return;
            }
            Vec3 pos = anchorPos(cue.anchor());
            VfxRuntime.Handle handle = VfxRuntime.play(level, cue.fx(), pos, cue.scale() * ctx.power(), cue.infinite() ? false : true);
            if (handle == null) {
                return;
            }
            if (cue.travel()) {
                // 飞行特效始终朝着技能方向，不随施法者转身而拐弯
                handle.executor().setRotationYXZ(yawFromDirection(), pitchFromDirection(), 0.0F);
            } else if (cue.followCasterRotation()) {
                Entity caster = ctx.caster();
                float yaw = caster != null ? caster.getYRot() : yawFromDirection();
                float pitch = caster != null ? caster.getXRot() : 0.0F;
                handle.executor().setRotationYXZ(yaw, pitch, 0.0F);
            }
            handles[index] = handle;
        }

        private void updateCue(VfxSkill.Cue cue, int index) {
            VfxRuntime.Handle handle = handles[index];
            if (handle == null) {
                return;
            }
            if (!handle.isAlive()) {
                handles[index] = null;
                return;
            }
            Vec3 pos = cue.travel() ? travelPos(cue) : anchorPos(cue.anchor());
            handle.executor().setPosition(pos);
            if (cue.followCasterRotation() && !cue.travel()) {
                Entity caster = ctx.caster();
                if (caster != null) {
                    handle.executor().setRotationYXZ(caster.getYRot(), caster.getXRot(), 0.0F);
                }
            }
        }

        /**
         * 飞行特效的位置：从技能起点沿技能方向飞向目标点。
         *
         * <p>方向用技能下发时的方向、而不是施法者当前朝向 —— 生物在飞行途中转身也不会把已经射出去的矛拐弯，
         * 这正是「特效必须跟随技能方向」的要求。</p>
         */
        private Vec3 travelPos(VfxSkill.Cue cue) {
            int elapsed = age - cue.startTick();
            float t = cue.travelProgress(elapsed);
            Vec3 from = ctx.origin();
            Vec3 to = ctx.target() != null ? ctx.target() : ctx.origin().add(ctx.direction().scale(12.0));
            return from.add(to.subtract(from).scale(t));
        }

        private Vec3 anchorPos(VfxSkill.Anchor anchor) {
            Entity caster = ctx.caster();
            return switch (anchor) {
                case CASTER -> caster != null ? caster.getEyePosition() : ctx.origin();
                case CASTER_GROUND -> groundOf(caster);
                case ORIGIN -> ctx.origin();
                case TARGET -> ctx.target() != null ? ctx.target() : ctx.origin().add(ctx.direction().scale(8.0));
                case FIELD_CENTER -> ctx.ground();
            };
        }

        private Vec3 groundOf(@Nullable Entity caster) {
            if (caster == null) {
                return ctx.ground();
            }
            Level level = caster.level();
            net.minecraft.core.BlockPos pos = caster.blockPosition();
            for (int i = 0; i <= 4; i++) {
                net.minecraft.core.BlockPos below = pos.below(i);
                if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                    return new Vec3(caster.getX(), below.getY() + 1.0, caster.getZ());
                }
            }
            return caster.position();
        }

        private float yawFromDirection() {
            Vec3 d = ctx.direction();
            return (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
        }

        private float pitchFromDirection() {
            Vec3 d = ctx.direction();
            return (float) (-Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, d.y)))));
        }

        private void stopAll() {
            for (VfxRuntime.Handle handle : handles) {
                if (handle != null) {
                    handle.stop();
                }
            }
            java.util.Arrays.fill(handles, null);
        }
    }
}
