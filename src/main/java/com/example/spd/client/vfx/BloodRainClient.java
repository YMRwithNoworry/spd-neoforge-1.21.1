package com.example.spd.client.vfx;

import com.example.spd.Spd;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * 客户端血雨天气（client-only）。
 *
 * <p><b>为什么不像技能那样走 {@code VfxClient} 编排</b>：技能是"某人放了一次"，而血雨是<b>天气状态</b>
 * —— 每个客户端只该在自己身边下一场雨，与"谁触发的、离触发者多远"无关。走技能广播的话，
 * 128 格内每个玩家的施法都会发给所有人，同一个客户端会把同一种雨叠 N 份。所以这里自己管一层
 * 常驻运行时：收到状态包 → 在本地玩家身边铺雨幕，每 tick 把雨幕挪到玩家身上，状态关掉就收掉。</p>
 *
 * <p>雨滴粒子是<b>世界空间</b>的（{@code simulationSpace: World}）：雨幕跟着玩家平移，但已经落下的
 * 雨滴留在世界里，所以玩家走动时不会出现"整片雨跟着人斜着飘"。</p>
 *
 * <p>与技能特效共用运行时管理器 {@link VfxRuntime}，因此同样受分层开关、强度倍率、并发上限约束；
 * 与 Photon2 冲突的性能模组（particle_core）会整体禁用特效，血雨自然也在其中。</p>
 */
public final class BloodRainClient {

    /** 常驻的三层雨幕：正雨、贴地血雾、落地溅射。 */
    private static final List<ResourceLocation> LAYERS = List.of(
            VfxEffects.BLOOD_RAIN_DROPS,
            VfxEffects.BLOOD_RAIN_MIST,
            VfxEffects.BLOOD_RAIN_SPLASH);

    private static final VfxRuntime.Handle[] HANDLES = new VfxRuntime.Handle[LAYERS.size()];

    /** 前奏（天色压下来）：只播一次，播完自动退场。 */
    private static VfxRuntime.Handle omen;
    private static boolean omenPlayed;

    private static boolean active;
    private static float intensity = 1.0F;

    private BloodRainClient() {
    }

    /**
     * 设置天气状态。<b>幂等</b>：服务端会周期性重发同一个状态（掉包/迟到也能自愈），
     * 重复打开不会把雨幕叠成两份。
     */
    public static void setState(boolean nowActive, float newIntensity) {
        if (nowActive && !active) {
            omenPlayed = false;
        }
        active = nowActive;
        intensity = Math.max(0.05F, Math.min(2.0F, newIntensity));
        if (!active) {
            stopLayers();
        }
    }

    /** 客户端每 tick 由 {@link VfxClientSetup} 调用。 */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            stopLayers();
            omenPlayed = false;
            return;
        }
        if (!active || !VfxLayerConfig.isEnabled(VfxLayerConfig.LAYER_EMITTER)) {
            stopLayers();
            return;
        }
        Vec3 pos = minecraft.player.position();
        if (!omenPlayed) {
            omenPlayed = true;
            omen = VfxRuntime.play(minecraft.level, VfxEffects.BLOOD_RAIN_OMEN, pos, intensity, true);
        }
        if (omen != null && !omen.isAlive()) {
            omen = null;
        }
        for (int i = 0; i < LAYERS.size(); i++) {
            keepLayer(i, minecraft, pos);
        }
        VfxPostFx.beginRain(intensity);
    }

    /** 退出世界时清空（{@link VfxClientSetup} 在 LevelEvent.Unload 里调用）。 */
    public static void clear() {
        active = false;
        omenPlayed = false;
        stopLayers();
    }

    public static boolean isActive() {
        return active;
    }

    private static void keepLayer(int index, Minecraft minecraft, Vec3 pos) {
        VfxRuntime.Handle handle = HANDLES[index];
        if (handle == null || !handle.isAlive()) {
            // 循环发射器不会自己结束，所以 autoRemove 传 false，由这里负责生命周期。
            HANDLES[index] = VfxRuntime.play(minecraft.level, LAYERS.get(index), pos, intensity, false);
            return;
        }
        handle.executor().setPosition(pos);
    }

    private static void stopLayers() {
        for (int i = 0; i < HANDLES.length; i++) {
            if (HANDLES[i] != null) {
                HANDLES[i].stop();
                HANDLES[i] = null;
            }
        }
        if (omen != null) {
            omen.stop();
            omen = null;
        }
        VfxPostFx.stopRain();
    }

    /** 开发期自检用：把当前状态写进日志。 */
    public static String describe() {
        int alive = 0;
        for (VfxRuntime.Handle handle : HANDLES) {
            if (handle != null && handle.isAlive()) {
                alive++;
            }
        }
        return "active=" + active + " intensity=" + intensity + " 雨幕层=" + alive + "/" + LAYERS.size()
                + " 前奏=" + (omenPlayed ? "已播" : "未播");
    }
}
