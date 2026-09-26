package com.example.spd.vfx;

import com.example.spd.client.vfx.VfxSkill;
import com.example.spd.network.SkillVfxBroadcaster;
import com.example.spd.network.SkillVfxPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 技能演出的服务端触发入口（通用代码，<b>不引用任何 Photon2 / 客户端类</b>）。
 *
 * <p>实体、目标 AI、伤害结算这些专用服务器也会加载的代码只调用这里的方法；真正的播放走
 * {@link SkillVfxBroadcaster} → S2C 包 → 客户端 {@code VfxClient}。这样服务端永远不知道
 * 特效长什么样，改视觉也完全不用碰 AI。</p>
 *
 * <p>所有方法都做了「先检查技能是否存在」的短路：资源缺失时安静地什么都不做，不会刷日志也不会崩。</p>
 */
public final class SpdVfxTriggers {

    /** 技能 id 常量，避免各处写字符串常量写错。 */
    public static final String INFECTION_BURST = "infection_burst";
    public static final String HATRED_FIELD = "hatred_field";
    public static final String BLACK_TIDE = "black_tide";
    public static final String INFECTION_SPEARS = "infection_spears";
    public static final String FLESH_RECONSTRUCTION = "flesh_reconstruction";
    public static final String MIMIC_BURST = "mimic_burst";
    public static final String INFECTION_CHAIN = "infection_chain";
    public static final String BLACK_ECLIPSE = "black_eclipse";
    public static final String GAZE = "gaze";
    public static final String NEURAL_NETWORK = "neural_network";

    private SpdVfxTriggers() {
    }

    /** 技能是否已经登记（编排表存在）。 */
    public static boolean known(String skillId) {
        return SpdVfxSkills.get(skillId) != null;
    }

    /** 以施法者自身位置与朝向放一次技能。 */
    public static void cast(Entity caster, String skillId, float power) {
        cast(caster, skillId, power, null);
    }

    /**
     * 以施法者自身位置与朝向放一次技能。
     *
     * @param target 目标点（可空：自动取视线前方 8 格）
     */
    public static void cast(Entity caster, String skillId, float power, @Nullable Vec3 target) {
        if (caster == null || caster.level().isClientSide || !known(skillId)) {
            return;
        }
        Vec3 origin = caster.position().add(0.0, caster.getBbHeight() * 0.5, 0.0);
        Vec3 dir = SkillVfxBroadcaster.facingOf(caster);
        Vec3 tgt = target != null ? target : origin.add(dir.scale(8.0));
        SkillVfxBroadcaster.broadcast(
                caster, skillId, origin, dir, tgt, power, seedOf(caster, skillId), false);
    }

    /** 在指定坐标放一次技能（没有施法者，用于地面/命中点特效）。 */
    public static void castAt(Entity source, String skillId, Vec3 origin, Vec3 direction, float power) {
        if (source == null || source.level().isClientSide || !known(skillId)) {
            return;
        }
        if (!(source.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            return;
        }
        SkillVfxBroadcaster.broadcastAt(
                serverLevel, source, skillId, origin, direction, origin.add(direction.scale(8.0)),
                power, seedOf(source, skillId), false);
    }

    /**
     * 从 A 点指向 B 点放一次技能（链式传染、远程飞行这类「有明确起终点」的演出）。
     *
     * @param source 用于取世界与随机种子的实体（可以是攻击者）
     * @param from   技能起点
     * @param to     技能目标点
     */
    public static void castBetween(Entity source, String skillId, Vec3 from, Vec3 to, float power) {
        if (source == null || source.level().isClientSide || !known(skillId)) {
            return;
        }
        if (!(source.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            return;
        }
        Vec3 delta = to.subtract(from);
        Vec3 dir = delta.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : delta.normalize();
        SkillVfxBroadcaster.broadcastAt(
                serverLevel, source, skillId, from, dir, to, power, seedOf(source, skillId), false);
    }

    /** 结束常驻特效（领域、日蚀、凝视这类有持续时间的技能）。 */
    public static void stop(Entity caster, String skillId) {
        if (caster == null || caster.level().isClientSide || !known(skillId)) {
            return;
        }
        if (!(caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            return;
        }
        SkillVfxBroadcaster.broadcastAt(
                serverLevel, caster, skillId, caster.position(), SkillVfxBroadcaster.facingOf(caster),
                caster.position(), 1.0F, 0L, true);
    }

    /** 凝视开始（Boss 锁定玩家）：常驻到 {@link #stop} 为止。 */
    public static void gazeStart(LivingEntity caster) {
        if (caster == null || caster.level().isClientSide || !known(GAZE)) {
            return;
        }
        LivingEntity target = caster instanceof net.minecraft.world.entity.Mob mob ? mob.getTarget() : null;
        Vec3 to = target != null ? target.position().add(0.0, target.getBbHeight() * 0.5, 0.0) : null;
        // 凝视是唯一一个允许“几乎不发光”的技能：威力压低，靠眼睛与屏幕表现
        cast(caster, GAZE, 0.7F, to);
    }

    public static void gazeStop(LivingEntity caster) {
        stop(caster, GAZE);
    }

    /**
     * 每次释放的随机种子：由实体 UUID + 技能 id 派生，所以同一次释放对所有玩家一致，
     * 不同实体/不同技能之间又互不相同（客户端据此让粒子分布略有差别）。
     */
    private static long seedOf(Entity caster, String skillId) {
        return SkillVfxPayload.seedFrom(caster.getUUID(), skillId.hashCode());
    }

    /** 供命令/调试使用：技能编排是否存在且四段齐全。 */
    public static String describe(String skillId) {
        VfxSkill skill = SpdVfxSkills.get(skillId);
        if (skill == null) {
            return skillId + " -> 未登记";
        }
        StringBuilder sb = new StringBuilder(skill.id()).append(" (").append(skill.durationTicks()).append("t, ")
                .append(skill.cues().size()).append(" 条)");
        for (VfxSkill.Phase phase : VfxSkill.Phase.values()) {
            sb.append(' ').append(skill.hasPhase(phase) ? phase.name().charAt(0) : '-');
        }
        return sb.toString();
    }
}
