package com.example.spd.network;

/**
 * 服务端侧 VFX 触发开关（通用代码，专用服务器也会加载）。
 *
 * <p>服务端只决定“要不要广播技能事件”，其余什么都不管。开关可以让运维在没有客户端特效需求时
 * 完全关掉这条链路（省带宽、便于排查）。</p>
 */
public final class SkillVfxConfig {

    /** 是否广播技能演出事件。 */
    private static volatile boolean broadcast = true;
    /** 是否把每次广播写进日志。 */
    private static volatile boolean debugLog = Boolean.getBoolean("spd.vfx.debug");

    private SkillVfxConfig() {
    }

    public static boolean broadcast() {
        return broadcast;
    }

    public static void setBroadcast(boolean value) {
        broadcast = value;
    }

    public static boolean debugLog() {
        return debugLog;
    }

    public static void setDebugLog(boolean value) {
        debugLog = value;
    }
}
