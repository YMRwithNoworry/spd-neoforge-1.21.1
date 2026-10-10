package com.example.spd.client.weather;

import com.example.spd.network.BloodRainPayload;

/** 只由客户端主线程处理血雨状态。 */
public final class BloodRainClientHandler {
    private BloodRainClientHandler() {}
    public static void handle(BloodRainPayload payload) {
        BloodRainClient.setState(payload.active(), payload.intensity());
    }
}
