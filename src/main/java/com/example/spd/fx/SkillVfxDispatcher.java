package com.example.spd.fx;

import com.example.spd.Spd;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 通用代码 → 客户端 VFX 的转发点。
 *
 * <p>和已有的 {@link EyeFxDispatcher} 同一个思路：实体、命令、伤害结算这些<b>专用服务器也会加载</b>的
 * 代码里，不允许出现任何 Photon2 类型，否则服务器在链接方法时就会去找只有客户端的类并
 * {@code NoClassDefFoundError}。这里只放一个 {@link Handler} 函数接口，真正的实现在
 * {@code client/vfx} 包里，由 {@code FMLClientSetupEvent} 注册进来。</p>
 */
public final class SkillVfxDispatcher {

    /** 客户端实现：播放一次技能演出。 */
    @FunctionalInterface
    public interface Handler {
        void play(String skillId, @Nullable Entity caster, Vec3 origin, Vec3 direction, Vec3 target, float power, long seed, boolean stop);
    }

    @Nullable
    private static volatile Handler handler;

    private SkillVfxDispatcher() {
    }

    /** 客户端在 FMLClientSetupEvent 里注册实现。 */
    public static void setHandler(@Nullable Handler value) {
        handler = value;
    }

    public static boolean isInstalled() {
        return handler != null;
    }

    /**
     * 请求播放一次技能演出。未安装（专用服务器、或客户端还没初始化）时安静地什么都不做。
     */
    public static void play(
            String skillId,
            @Nullable Entity caster,
            Vec3 origin,
            Vec3 direction,
            Vec3 target,
            float power,
            long seed,
            boolean stop) {
        Handler h = handler;
        if (h == null) {
            if (com.example.spd.network.SkillVfxConfig.debugLog()) {
                Spd.LOGGER.debug("[spd-vfx] 收到技能 {} 但客户端 VFX 未安装（专用服务器？），忽略", skillId);
            }
            return;
        }
        h.play(skillId, caster, origin, direction, target, power, seed, stop);
    }
}
