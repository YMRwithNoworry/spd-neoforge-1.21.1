package com.example.spd.client.weather;

import com.example.spd.Spd;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * 客户端血雨状态（client-only）。
 *
 * <p>服务端只发"在下 / 不下了"，这里保存状态并驱动三样东西：雨丝渲染（{@link BloodRainRenderer}）、
 * 雾气与压边（{@link BloodRainAtmosphere}）、循环雨声（{@link BloodRainSound}）。</p>
 *
 * <p>状态是<b>幂等</b>的：服务端会周期性重发，重复打开不会把雨叠成两份（渲染器只有一份雨）。</p>
 */
public final class BloodRainClient {

    /** 是否正在下血雨。 */
    private static boolean active;
    /** 强度倍率（0～2）。 */
    private static float intensity = 1.0F;
    /** 当前的循环雨声；没有在响时为 null。 */
    private static BloodRainSound sound;
    /** 距离下一次远处闷雷还有多少 tick。 */
    private static int nextThunderTicks = 200;
    /** 开发期自检强制打开用（不经过网络）。 */
    private static boolean forced;

    private BloodRainClient() {
    }

    public static boolean isActive() {
        return active;
    }

    public static float intensity() {
        return intensity;
    }

    /** 收到服务端状态（或开发期自检强制设置）。 */
    public static void setState(boolean nowActive, float newIntensity) {
        active = nowActive;
        intensity = Math.max(0.05F, Math.min(2.0F, newIntensity));
        if (!active) {
            stopSound();
        }
    }

    /** 开发期自检用：本地强行打开/关闭，不走网络。 */
    public static void setForced(boolean nowActive, float newIntensity) {
        forced = nowActive;
        setState(nowActive, newIntensity);
    }

    public static boolean isForced() {
        return forced;
    }

    /** 客户端每 tick 调用一次。 */
    public static void tick(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null) {
            stopSound();
            return;
        }
        if (!active) {
            stopSound();
            BloodRainRenderer.clear();
            return;
        }
        BloodRainRenderer.tick(minecraft);
        tickSound(minecraft);
        tickThunder(minecraft);
    }

    /** 退出世界时清空。 */
    public static void clear() {
        active = false;
        forced = false;
        stopSound();
        BloodRainRenderer.clear();
    }

    private static void tickSound(Minecraft minecraft) {
        if (sound == null) {
            sound = new BloodRainSound();
            minecraft.getSoundManager().play(sound);
        }
        sound.update(intensity);
    }

    private static void stopSound() {
        if (sound != null) {
            sound.stopNow();
            sound = null;
        }
    }

    /**
     * 远处闷雷：血雨里偶尔滚一声，音调压低、音量很小 —— 这是"压抑"最省力也最有效的一笔。
     */
    private static void tickThunder(Minecraft minecraft) {
        if (--nextThunderTicks > 0) {
            return;
        }
        nextThunderTicks = 400 + minecraft.level.random.nextInt(600);
        if (minecraft.level.random.nextFloat() > 0.5F * intensity) {
            return;
        }
        minecraft.level.playLocalSound(
                minecraft.player.getX(),
                minecraft.player.getY(),
                minecraft.player.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundSource.WEATHER,
                0.22F * intensity,
                0.55F + minecraft.level.random.nextFloat() * 0.15F,
                false);
        if (Spd.LOGGER.isDebugEnabled()) {
            Spd.LOGGER.debug("[spd-weather] 血雨闷雷");
        }
    }
}
