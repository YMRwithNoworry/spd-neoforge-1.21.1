package com.example.spd.fx;

import org.jetbrains.annotations.Nullable;

/**
 * 血雨天气 → 客户端特效的转发点（与 {@link SkillVfxDispatcher}、{@link EyeFxDispatcher} 同一模式）。
 *
 * <p>天气是服务端判定的通用逻辑，专用服务器也会加载；而雨幕的实现只用客户端类（Photon2）。
 * 这里只留一个函数接口，真正的实现在 {@code client/vfx/BloodRainClient}，由客户端在
 * {@code FMLClientSetupEvent} 里注册。</p>
 *
 * <p>与技能特效的区别：血雨是<b>状态</b>而不是"放一次"，所以接口是 {@code apply(active, intensity)}
 * —— 重复下发同一个状态必须幂等，客户端自己负责"已经在下的雨不要重开一份"。</p>
 */
public final class BloodRainFxDispatcher {

    /** 客户端实现：打开/关闭血雨。 */
    @FunctionalInterface
    public interface Handler {
        void apply(boolean active, float intensity);
    }

    @Nullable
    private static volatile Handler handler;

    private BloodRainFxDispatcher() {
    }

    /** 客户端在 FMLClientSetupEvent 里注册实现。 */
    public static void setHandler(@Nullable Handler value) {
        handler = value;
    }

    public static boolean isInstalled() {
        return handler != null;
    }

    /** 下发天气状态；未安装（专用服务器、客户端未初始化）时安静地什么都不做。 */
    public static void apply(boolean active, float intensity) {
        Handler h = handler;
        if (h == null) {
            return;
        }
        h.apply(active, Math.max(0.0F, Math.min(2.0F, intensity)));
    }
}
