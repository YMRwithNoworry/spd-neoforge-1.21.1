package com.example.spd.client.weather;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * 血雨的循环环境声（client-only）。
 *
 * <p>复用原版的 {@code weather.rain} 素材但把它<b>压低音调、放慢</b>（0.72 倍速）：同样的雨声，
 * 低八度之后从"下雨"变成"雨压在天上"。它挂在 {@code WEATHER} 音源上，所以玩家的天气音量滑条照样管用。</p>
 *
 * <p>用 {@link AbstractTickableSoundInstance} 而不是自定义 {@code SoundInstance}：音量、音调、循环、
 * 相对听者位置这些都由基类处理好了，这里只需要每 tick 更新音量并在天气结束时停掉。</p>
 */
public final class BloodRainSound extends AbstractTickableSoundInstance {

    private float intensity = 1.0F;
    private boolean stopped;

    public BloodRainSound() {
        super(SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, RandomSource.create());
        this.looping = true;
        // 相对听者：雨在四面八方，不该有方向感（也不该随玩家走动而"移动声源"）。
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.volume = 0.0F;
        this.pitch = 0.72F;
    }

    /** 更新强度（音量随强度走）。 */
    public void update(float newIntensity) {
        this.intensity = newIntensity;
        this.volume = Math.min(1.0F, 0.30F * newIntensity);
    }

    /** 立刻停掉（天气结束、退出世界）。 */
    public void stopNow() {
        this.stopped = true;
        this.volume = 0.0F;
    }

    @Override
    public void tick() {
        if (stopped) {
            return;
        }
        // 音量平滑跟随，避免开始/结束时"啪"地一声。
        float target = Math.min(1.0F, 0.30F * intensity);
        this.volume += (target - this.volume) * 0.05F;
    }

    @Override
    public boolean isStopped() {
        return stopped;
    }
}
