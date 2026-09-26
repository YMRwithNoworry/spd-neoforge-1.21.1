package com.example.spd.network;

import com.example.spd.Spd;
import com.example.spd.fx.SkillVfxDispatcher;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * 服务端广播技能演出事件的入口（通用代码）。
 *
 * <p>服务端的职责到此为止：判定、冷却、伤害都由调用方负责，这里只把“谁在哪里放了什么”发给
 * 看得到的玩家，顺带交给本机（单人游戏）的 {@link SkillVfxDispatcher}。这样单人模式下不需要绕一圈网络，
 * 多人模式下所有客户端拿到的是同一组参数，表现一致。</p>
 */
public final class SkillVfxBroadcaster {

    /** 广播半径（格）：超出视距的玩家不需要收包。 */
    private static final double RADIUS = 128.0;

    /** 没有施法者时用的空 UUID。 */
    private static final java.util.UUID ZERO_UUID = new java.util.UUID(0L, 0L);

    private SkillVfxBroadcaster() {
    }

    /**
     * 广播一次技能演出。
     *
     * @param caster    施法者（可为 null，例如纯坐标技能）
     * @param skillId   技能 id
     * @param origin    技能原点
     * @param direction 技能朝向（会归一化）
     * @param target    目标点（没有传 null）
     * @param power     威力倍率
     * @param seed      随机种子（同一次对所有玩家一致）
     */
    public static void broadcast(
            @Nullable Entity caster,
            String skillId,
            Vec3 origin,
            Vec3 direction,
            @Nullable Vec3 target,
            float power,
            long seed) {
        broadcast(caster, skillId, origin, direction, target, power, seed, false);
    }

    /** 广播一次技能演出；{@code stop=true} 表示结束常驻特效。 */
    public static void broadcast(
            @Nullable Entity caster,
            String skillId,
            Vec3 origin,
            Vec3 direction,
            @Nullable Vec3 target,
            float power,
            long seed,
            boolean stop) {
        if (caster != null && caster.level() instanceof ServerLevel level) {
            broadcastAt(level, caster, skillId, origin, direction, target, power, seed, stop);
        } else {
            localOnly(caster, skillId, origin, direction, target, power, seed, stop);
        }
    }

    /**
     * 在指定世界里广播（不要求有施法者实体；坐标型技能与 {@code /spd vfx playAt} 走这条）。
     *
     * @param level   目标世界（服务端世界）
     * @param caster  施法者，可为 null：此时客户端不会把特效挂在实体上，只按坐标播放
     */
    public static void broadcastAt(
            ServerLevel level,
            @Nullable Entity caster,
            String skillId,
            Vec3 origin,
            Vec3 direction,
            @Nullable Vec3 target,
            float power,
            long seed,
            boolean stop) {
        if (!SkillVfxConfig.broadcast()) {
            return;
        }
        Vec3 dir = normalize(direction);
        Vec3 tgt = target != null ? target : Vec3.ZERO;
        List<ServerPlayer> players = level.players();
        java.util.UUID casterUuid = caster != null ? caster.getUUID() : ZERO_UUID;
        for (ServerPlayer player : players) {
            if (player.distanceToSqr(origin) > RADIUS * RADIUS) {
                continue;
            }
            PacketDistributor.sendToPlayer(
                    player,
                    new SkillVfxPayload(
                            net.minecraft.resources.ResourceLocation.parse(skillId),
                            casterUuid,
                            origin,
                            dir,
                            tgt,
                            power,
                            seed,
                            stop));
        }
        localOnly(caster, skillId, origin, direction, target, power, seed, stop);
        if (SkillVfxConfig.debugLog()) {
            Spd.LOGGER.debug("[spd-vfx] 广播 {} @ {}（{} 名玩家）", skillId, origin, players.size());
        }
    }

    /** 单人/集成服务器：本机也需要播放（服务端玩家列表里没有“自己”这个概念时的兜底）。 */
    private static void localOnly(
            @Nullable Entity caster,
            String skillId,
            Vec3 origin,
            Vec3 direction,
            @Nullable Vec3 target,
            float power,
            long seed,
            boolean stop) {
        if (SkillVfxDispatcher.isInstalled()) {
            SkillVfxDispatcher.play(skillId, caster, origin, direction, target != null ? target : Vec3.ZERO, power, seed, stop);
        }
    }

    /** 从施法者朝向推导方向向量。 */
    public static Vec3 facingOf(Entity entity) {
        return entity.getLookAngle();
    }

    /** 施法者脚下的地面位置（用于地面型特效）。 */
    public static Vec3 groundOf(Entity entity) {
        ServerLevel level = entity.level() instanceof ServerLevel serverLevel ? serverLevel : null;
        BlockPos pos = entity.blockPosition();
        if (level != null) {
            for (int i = 0; i <= 4; i++) {
                BlockPos below = pos.below(i);
                if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                    return new Vec3(entity.getX(), below.getY() + 1.0, entity.getZ());
                }
            }
        }
        return entity.position();
    }

    private static Vec3 normalize(Vec3 vec) {
        double len = vec.length();
        return len < 1.0E-6 ? new Vec3(0, 0, 1) : vec.scale(1.0 / len);
    }
}
