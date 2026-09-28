package com.example.spd.client.weather;

import com.example.spd.network.BloodRainPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 血雨状态包的客户端入口（client-only，<b>必须极薄</b>）。
 *
 * <p>包处理函数是在 {@code RegisterPayloadHandlersEvent} 里登记的，事件分发会解析这个方法引用，
 * 于是被引用的类在<b>专用服务器</b>上也会被加载校验。所以这里只留一个方法、<b>没有任何字段</b>，
 * 真正干活的 {@link BloodRainClient} 放在 lambda 里 —— lambda 的目标方法句柄要等包真正到达客户端、
 * 这个方法被调用时才解析（血雨刚做完时踩过相反的写法，服务器直接
 * {@code Attempted to load class ... for invalid dist DEDICATED_SERVER} 起不来）。</p>
 */
public final class BloodRainClientHandler {

    private BloodRainClientHandler() {
    }

    public static void handle(BloodRainPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> BloodRainClient.setState(payload.active(), payload.intensity()));
    }
}
