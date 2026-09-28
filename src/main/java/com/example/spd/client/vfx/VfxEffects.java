package com.example.spd.client.vfx;

import com.example.spd.Spd;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * 特效资源 id 登记表。
 *
 * <p>约定：{@code assets/spd/fx/<id>.fx} ↔ {@code spd:<id>}。名字按
 * {@code <技能>_<阶段>} 组织，看到 id 就知道它属于哪个技能、哪一段演出。</p>
 *
 * <p>资源由 {@code tools/fxgen} 离线生成（Photon2 的 .fx 是它自己的 gzip NBT 格式），
 * 生成后由 {@link VfxAssetValidator} 用 Photon2 的真实加载路径校验。</p>
 */
public final class VfxEffects {

    /** 感染爆发。 */
    public static final ResourceLocation INFECTION_BURST_OMEN = id("infection_burst_omen");
    public static final ResourceLocation INFECTION_BURST_CHARGE = id("infection_burst_charge");
    public static final ResourceLocation INFECTION_BURST_CORE = id("infection_burst_core");
    public static final ResourceLocation INFECTION_BURST_BLAST = id("infection_burst_blast");
    public static final ResourceLocation INFECTION_BURST_SHOCKWAVE = id("infection_burst_shockwave");
    public static final ResourceLocation INFECTION_BURST_RESIDUE = id("infection_burst_residue");

    /** 恨意领域。 */
    public static final ResourceLocation HATRED_FIELD_SEED = id("hatred_field_seed");
    public static final ResourceLocation HATRED_FIELD_CORE = id("hatred_field_core");
    public static final ResourceLocation HATRED_FIELD_GROUND = id("hatred_field_ground");
    public static final ResourceLocation HATRED_FIELD_MOTES = id("hatred_field_motes");
    public static final ResourceLocation HATRED_FIELD_RIM = id("hatred_field_rim");

    /** 黑潮。 */
    public static final ResourceLocation BLACK_TIDE_GATHER = id("black_tide_gather");
    public static final ResourceLocation BLACK_TIDE_CREEP = id("black_tide_creep");
    public static final ResourceLocation BLACK_TIDE_WALL = id("black_tide_wall");
    public static final ResourceLocation BLACK_TIDE_CRASH = id("black_tide_crash");
    public static final ResourceLocation BLACK_TIDE_SPLASH = id("black_tide_splash");

    /** 感染之矛。 */
    public static final ResourceLocation SPEARS_TENDRILS = id("spears_tendrils");
    public static final ResourceLocation SPEARS_LOCK = id("spears_lock");
    public static final ResourceLocation SPEARS_VOLLEY = id("spears_volley");
    public static final ResourceLocation SPEARS_TRAIL = id("spears_trail");
    public static final ResourceLocation SPEARS_HIT = id("spears_hit");

    /** 血肉重构。 */
    public static final ResourceLocation RECONSTRUCTION_WOUND = id("reconstruction_wound");
    public static final ResourceLocation RECONSTRUCTION_SINEW = id("reconstruction_sinew");
    public static final ResourceLocation RECONSTRUCTION_GROWTH = id("reconstruction_growth");
    public static final ResourceLocation RECONSTRUCTION_SHELL = id("reconstruction_shell");

    /** 伪装爆裂。 */
    public static final ResourceLocation MIMIC_CALM = id("mimic_calm");
    public static final ResourceLocation MIMIC_CRACK = id("mimic_crack");
    public static final ResourceLocation MIMIC_ERUPT = id("mimic_erupt");
    public static final ResourceLocation MIMIC_TENDRILS = id("mimic_tendrils");

    /** 感染传染。 */
    public static final ResourceLocation CHAIN_MIST = id("chain_mist");
    public static final ResourceLocation CHAIN_LINK = id("chain_link");
    public static final ResourceLocation CHAIN_FLOW = id("chain_flow");
    public static final ResourceLocation CHAIN_ARRIVAL = id("chain_arrival");

    /** 黑色日蚀。 */
    public static final ResourceLocation ECLIPSE_DIM = id("eclipse_dim");
    public static final ResourceLocation ECLIPSE_SPHERE = id("eclipse_sphere");
    public static final ResourceLocation ECLIPSE_RIM = id("eclipse_rim");
    public static final ResourceLocation ECLIPSE_SHADOW = id("eclipse_shadow");
    public static final ResourceLocation ECLIPSE_RING = id("eclipse_ring");

    /** 凝视。 */
    public static final ResourceLocation GAZE_LOCK = id("gaze_lock");
    public static final ResourceLocation GAZE_EYE = id("gaze_eye");
    public static final ResourceLocation GAZE_BLINK = id("gaze_blink");

    /** 感染神经网络。 */
    public static final ResourceLocation NETWORK_STRANDS = id("network_strands");
    public static final ResourceLocation NETWORK_PULSE = id("network_pulse");
    public static final ResourceLocation NETWORK_CONTRACT = id("network_contract");
    public static final ResourceLocation NETWORK_CORE = id("network_core");
    public static final ResourceLocation NETWORK_DETONATION = id("network_detonation");
    public static final ResourceLocation NETWORK_SHARDS = id("network_shards");

    /** 血雨天气（常驻环境层，由 weather/SpdBloodRain 驱动，不是技能）。 */
    public static final ResourceLocation BLOOD_RAIN_OMEN = id("blood_rain_omen");
    public static final ResourceLocation BLOOD_RAIN_DROPS = id("blood_rain_drops");
    public static final ResourceLocation BLOOD_RAIN_MIST = id("blood_rain_mist");
    public static final ResourceLocation BLOOD_RAIN_SPLASH = id("blood_rain_splash");

    private VfxEffects() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, path);
    }

    /** 所有本模组特效 id → 中文说明，用于命令补全与调试输出。 */
    public static Map<ResourceLocation, String> catalog() {
        Map<ResourceLocation, String> map = new LinkedHashMap<>();
        map.put(INFECTION_BURST_OMEN, "感染爆发·预兆");
        map.put(INFECTION_BURST_CHARGE, "感染爆发·蓄力");
        map.put(INFECTION_BURST_CORE, "感染爆发·核心");
        map.put(INFECTION_BURST_BLAST, "感染爆发·爆裂");
        map.put(INFECTION_BURST_SHOCKWAVE, "感染爆发·冲击波");
        map.put(INFECTION_BURST_RESIDUE, "感染爆发·残留");
        map.put(HATRED_FIELD_SEED, "恨意领域·展开");
        map.put(HATRED_FIELD_CORE, "恨意领域·核心");
        map.put(HATRED_FIELD_GROUND, "恨意领域·地面裂纹");
        map.put(HATRED_FIELD_MOTES, "恨意领域·悬浮微尘");
        map.put(HATRED_FIELD_RIM, "恨意领域·边缘环");
        map.put(BLACK_TIDE_GATHER, "黑潮·汇聚");
        map.put(BLACK_TIDE_CREEP, "黑潮·爬行");
        map.put(BLACK_TIDE_WALL, "黑潮·浪墙");
        map.put(BLACK_TIDE_CRASH, "黑潮·扑击");
        map.put(BLACK_TIDE_SPLASH, "黑潮·飞溅");
        map.put(SPEARS_TENDRILS, "感染之矛·触手");
        map.put(SPEARS_LOCK, "感染之矛·锁定");
        map.put(SPEARS_VOLLEY, "感染之矛·齐射");
        map.put(SPEARS_TRAIL, "感染之矛·飞行拖尾");
        map.put(SPEARS_HIT, "感染之矛·命中");
        map.put(RECONSTRUCTION_WOUND, "血肉重构·创口");
        map.put(RECONSTRUCTION_SINEW, "血肉重构·细丝");
        map.put(RECONSTRUCTION_GROWTH, "血肉重构·生长");
        map.put(RECONSTRUCTION_SHELL, "血肉重构·甲壳");
        map.put(MIMIC_CALM, "伪装爆裂·伪装");
        map.put(MIMIC_CRACK, "伪装爆裂·裂纹");
        map.put(MIMIC_ERUPT, "伪装爆裂·爆发");
        map.put(MIMIC_TENDRILS, "伪装爆裂·触手");
        map.put(CHAIN_MIST, "感染传染·感染雾");
        map.put(CHAIN_LINK, "感染传染·连接线");
        map.put(CHAIN_FLOW, "感染传染·感染流");
        map.put(CHAIN_ARRIVAL, "感染传染·抵达");
        map.put(ECLIPSE_DIM, "黑色日蚀·压暗");
        map.put(ECLIPSE_SPHERE, "黑色日蚀·黑球");
        map.put(ECLIPSE_RIM, "黑色日蚀·暗红环");
        map.put(ECLIPSE_SHADOW, "黑色日蚀·地面阴影");
        map.put(ECLIPSE_RING, "黑色日蚀·扩散环");
        map.put(GAZE_LOCK, "凝视·锁定");
        map.put(GAZE_EYE, "凝视·眼睛");
        map.put(GAZE_BLINK, "凝视·瞬移黑闪");
        map.put(NETWORK_STRANDS, "神经网络·神经线");
        map.put(NETWORK_PULSE, "神经网络·脉冲");
        map.put(NETWORK_CONTRACT, "神经网络·收缩");
        map.put(NETWORK_CORE, "神经网络·核心");
        map.put(NETWORK_DETONATION, "神经网络·全场爆发");
        map.put(NETWORK_SHARDS, "神经网络·碎片");
        map.put(BLOOD_RAIN_OMEN, "血雨·天色压下来");
        map.put(BLOOD_RAIN_DROPS, "血雨·雨幕");
        map.put(BLOOD_RAIN_MIST, "血雨·贴地血雾");
        map.put(BLOOD_RAIN_SPLASH, "血雨·落地溅射");
        return map;
    }
}
