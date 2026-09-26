package com.example.spd.client.vfx;

import com.example.spd.Spd;

/**
 * VFX 分层开关与调试配置。
 *
 * <p>每个技能都是「粒子 / 拖尾 / 光束 + Shader + 后处理」叠出来的。调这些效果时最痛苦的是
 * 不知道哪一层出了问题，所以这里把每一层做成独立开关：可以只留粒子、只留后处理，或者整体降级。
 * 通过系统属性（{@code -Dspd.vfx.layers=particles,trail}）或游戏内命令 {@code /spd vfx layer} 控制，
 * 默认全部打开，正常游玩不受影响。</p>
 */
public final class VfxLayerConfig {

    /** 粒子/网格发射器（含网格粒子）。 */
    public static final int LAYER_EMITTER = 1;
    /** 拖尾与 AraTrail。 */
    public static final int LAYER_TRAIL = 1 << 1;
    /** 光束。 */
    public static final int LAYER_BEAM = 1 << 2;
    /** 力场与形状场。 */
    public static final int LAYER_FIELD = 1 << 3;
    /** 屏幕后处理（vignette / distortion / color shift）。 */
    public static final int LAYER_POST = 1 << 4;

    public static final int ALL = LAYER_EMITTER | LAYER_TRAIL | LAYER_BEAM | LAYER_FIELD | LAYER_POST;

    /** 是否把每次特效的起止写进日志（排查生命周期泄漏用）。 */
    private static boolean debugLog = Boolean.getBoolean("spd.vfx.debug");
    private static int mask = ALL;
    /** 全局强度倍率：低性能环境或玩家自选降级时使用。 */
    private static float intensity = 1.0F;

    static {
        String layers = System.getProperty("spd.vfx.layers", "");
        if (!layers.isBlank()) {
            mask = parse(layers);
        }
    }

    private VfxLayerConfig() {
    }

    public static boolean isEnabled(int layer) {
        return (mask & layer) != 0;
    }

    public static void setEnabled(int layer, boolean enabled) {
        mask = enabled ? (mask | layer) : (mask & ~layer);
    }

    public static int mask() {
        return mask;
    }

    public static void setMask(int value) {
        mask = value & ALL;
    }

    public static float intensity() {
        return intensity;
    }

    public static void setIntensity(float value) {
        intensity = Math.max(0.0F, Math.min(2.0F, value));
    }

    public static boolean debugLog() {
        return debugLog;
    }

    public static void setDebugLog(boolean value) {
        debugLog = value;
    }

    public static String describe() {
        StringBuilder sb = new StringBuilder();
        append(sb, LAYER_EMITTER, "emitter");
        append(sb, LAYER_TRAIL, "trail");
        append(sb, LAYER_BEAM, "beam");
        append(sb, LAYER_FIELD, "field");
        append(sb, LAYER_POST, "post");
        return sb.length() == 0 ? "(none)" : sb.toString();
    }

    private static void append(StringBuilder sb, int layer, String name) {
        if (isEnabled(layer)) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(name);
        }
    }

    /** 解析 "particles,trail,post" 这类列表；"all" / "none" 也认。 */
    public static int parse(String value) {
        String v = value.trim().toLowerCase(java.util.Locale.ROOT);
        if (v.isEmpty() || v.equals("all")) {
            return ALL;
        }
        if (v.equals("none")) {
            return 0;
        }
        int result = 0;
        for (String part : v.split("[,\\s]+")) {
            switch (part) {
                case "emitter", "particle", "particles", "mesh" -> result |= LAYER_EMITTER;
                case "trail", "trails", "aratrail" -> result |= LAYER_TRAIL;
                case "beam", "beams" -> result |= LAYER_BEAM;
                case "field", "forcefield" -> result |= LAYER_FIELD;
                case "post", "postfx", "postprocessing" -> result |= LAYER_POST;
                default -> Spd.LOGGER.warn("[spd-vfx] 未知的 VFX 层 '{}'（可选：emitter/trail/beam/field/post）", part);
            }
        }
        return result;
    }
}
