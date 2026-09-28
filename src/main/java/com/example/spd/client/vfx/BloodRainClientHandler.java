package com.example.spd.client.vfx;

import com.example.spd.network.BloodRainPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 客户端血雨状态包的入口（client-only，<b>必须做得极薄</b>）。
 *
 * <p>为什么不能直接在 {@code BloodRainPayloads} 里引用 {@link BloodRainClient}：包处理函数是在
 * {@code RegisterPayloadHandlersEvent} 里登记的，而事件分发会<b>解析这个方法引用</b>，于是
 * {@code BloodRainClient} 在<b>专用服务器</b>上也会被加载与校验 —— 它的字段里有
 * {@code VfxRuntime.Handle[]}、方法体里有 {@code Minecraft.getInstance().level}，
 * 一路链到 Photon2 与 {@code ClientLevel}，服务器直接
 * {@code Attempted to load class net/minecraft/client/multiplayer/ClientLevel for invalid dist
 * DEDICATED_SERVER} 起不来（实测踩过）。</p>
 *
 * <p>所以这里只保留一个方法、<b>没有任何字段</b>，把真正的逻辑放进 lambda：lambda 的目标方法句柄
 * 要等到包里真正到达客户端、这个方法被调用时才会解析，专用服务器永远不会走到那一步。
 * 与已有的 {@code VfxClientHandler} 同一套路。</p>
 */
public final class BloodRainClientHandler {

    private BloodRainClientHandler() {
    }

    public static void handle(BloodRainPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> BloodRainClient.setState(payload.active(), payload.intensity()));
    }
}
