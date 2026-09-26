package com.example.spd.network;

import com.example.spd.Spd;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * 服务端 → 客户端：某个生物开始/结束一次技能演出。
 *
 * <p>服务端只广播“事实”：技能 id、施法者、原点、方向、目标点、威力与随机种子。客户端独立计算
 * 视觉表现（{@code .fx} 里的粒子、拖尾、后处理）。这样包很小，而且视觉改动完全不用动服务端。</p>
 *
 * <p>这个类是<b>通用</b>代码：专用服务器会加载它，所以它不允许引用任何 Photon2 / 客户端类，
 * 真正的播放通过 {@link SkillVfxDispatcher} 间接转发。</p>
 *
 * @param skillId   技能 id（对应客户端 {@code VfxSkills} 里的编排表）
 * @param casterUuid 施法者 UUID（客户端据此找到实体并让特效跟随）
 * @param origin    技能原点（世界坐标）
 * @param direction 技能朝向（单位向量）
 * @param target    目标点（没有时用 {@link Vec3#ZERO}）
 * @param power     威力倍率（0～2，客户端据此缩放特效）
 * @param seed      随机种子（客户端据此让每次表现略有差别，但同一次对所有玩家一致）
 * @param stop      是否是“结束”事件（true 时客户端停止该技能正在播的常驻特效）
 */
public record SkillVfxPayload(
        ResourceLocation skillId,
        UUID casterUuid,
        Vec3 origin,
        Vec3 direction,
        Vec3 target,
        float power,
        long seed,
        boolean stop) implements CustomPacketPayload {

    public static final ResourceLocation TYPE_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "skill_vfx");

    public static final StreamCodec<FriendlyByteBuf, SkillVfxPayload> STREAM_CODEC =
            CustomPacketPayload.codec(SkillVfxPayload::write, SkillVfxPayload::read);

    public static final CustomPacketPayload.Type<SkillVfxPayload> TYPE =
            new CustomPacketPayload.Type<>(TYPE_ID);

    private static void write(SkillVfxPayload payload, FriendlyByteBuf buf) {
        buf.writeResourceLocation(payload.skillId);
        buf.writeUUID(payload.casterUuid);
        writeVec(buf, payload.origin);
        writeVec(buf, payload.direction);
        writeVec(buf, payload.target);
        buf.writeFloat(payload.power);
        buf.writeVarLong(payload.seed);
        buf.writeBoolean(payload.stop);
    }

    private static SkillVfxPayload read(FriendlyByteBuf buf) {
        ResourceLocation skillId = buf.readResourceLocation();
        UUID caster = buf.readUUID();
        Vec3 origin = readVec(buf);
        Vec3 direction = readVec(buf);
        Vec3 target = readVec(buf);
        float power = buf.readFloat();
        long seed = buf.readVarLong();
        boolean stop = buf.readBoolean();
        return new SkillVfxPayload(skillId, caster, origin, direction, target, power, seed, stop);
    }

    private static void writeVec(FriendlyByteBuf buf, Vec3 vec) {
        buf.writeDouble(vec.x);
        buf.writeDouble(vec.y);
        buf.writeDouble(vec.z);
    }

    private static Vec3 readVec(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** 便于测试：从 UUID 派生一个稳定的随机种子。 */
    public static long seedFrom(UUID uuid, long salt) {
        long mixed = uuid.getMostSignificantBits() * 0x9E3779B97F4A7C15L
                ^ uuid.getLeastSignificantBits()
                ^ salt * 0xC2B2AE3D27D4EB4FL;
        mixed ^= mixed >>> 33;
        mixed *= 0xFF51AFD7ED558CCDL;
        mixed ^= mixed >>> 33;
        return mixed;
    }

    /** 可选目标点的辅助表示。 */
    public Optional<Vec3> targetOrEmpty() {
        return target.equals(Vec3.ZERO) ? Optional.empty() : Optional.of(target);
    }
}
