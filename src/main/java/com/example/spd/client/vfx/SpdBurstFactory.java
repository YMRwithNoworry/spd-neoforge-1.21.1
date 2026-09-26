package com.example.spd.client.vfx;

import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;

/**
 * {@link EmissionSetting.Burst} 的构造助手。
 *
 * <p>Photon2 的 {@code EmissionSetting.Burst} 只能通过编辑器 UI「加一个默认爆发再改」；
 * 这里直接用它公开的构造器与 setter 造出来（{@code time}/{@code cycles}/{@code interval}/
 * {@code probability} 是 public 字段，{@code count} 有 public setter）。</p>
 *
 * <p>注意：不要把这个类放到 {@code com.lowdragmc.photon.*} 包下 —— 模组模块与 Photon2 模块
 * 会同时导出同一个包，ModLauncher 直接以 {@code ResolutionException} 启动失败。</p>
 */
public final class SpdBurstFactory {

    private SpdBurstFactory() {
    }

    /**
     * 造一个「第 {@code time} tick 爆发 {@code count} 个」的突发发射。
     *
     * @param time  tick（相对特效开始）
     * @param count 数量
     */
    public static EmissionSetting.Burst of(int time, int count) {
        EmissionSetting.Burst burst = new EmissionSetting.Burst();
        burst.time = time;
        burst.setCount(NumberFunction.constant(count));
        burst.cycles = 1;
        burst.interval = 1;
        burst.probability = 1.0F;
        return burst;
    }
}
