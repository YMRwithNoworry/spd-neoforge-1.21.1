package com.example.spd.vfx;

import com.example.spd.client.vfx.VfxEffects;
import com.example.spd.client.vfx.VfxLayerConfig;
import com.example.spd.client.vfx.VfxSkill;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * 技能 VFX 编排总表（10 个技能 + 1 个领域）。
 *
 * <p><b>注意</b>：这个类本身不引用任何 Photon2 类型，只描述编排；真正的播放由
 * {@code client/vfx} 里的运行时完成。这样服务端的命令、事件也可以安全地按 id 查表（只读名字与时长），
 * 而不会把客户端类拖进服务器。</p>
 *
 * <p>统一结构：<b>预兆 → 蓄力 → 爆发 → 残留</b>。每个技能的编排都遵守这个节奏，
 * 所以玩家看到任何一段前摇都能认出“要放技能了”。</p>
 */
public final class SpdVfxSkills {

    /** 技能 id → 编排表。 */
    private static final Map<String, VfxSkill> SKILLS = new LinkedHashMap<>();

    static {
        register(buildInfectionBurst());
        register(buildHatredField());
        register(buildBlackTide());
        register(buildInfectionSpears());
        register(buildFleshReconstruction());
        register(buildMimicBurst());
        register(buildInfectionChain());
        register(buildBlackEclipse());
        register(buildGaze());
        register(buildNeuralNetwork());
    }

    private SpdVfxSkills() {
    }

    private static void register(VfxSkill skill) {
        SKILLS.put(skill.id(), skill);
    }

    @Nullable
    public static VfxSkill get(String id) {
        return SKILLS.get(id);
    }

    public static List<VfxSkill> all() {
        return List.copyOf(SKILLS.values());
    }

    public static List<String> ids() {
        return List.copyOf(SKILLS.keySet());
    }

    // ------------------------------------------------------------------
    // 01 感染爆发：先停止 → 液体回流 → 核心变亮 → 静止 0.15～0.3s → 爆炸 → 残留
    // ------------------------------------------------------------------
    private static VfxSkill buildInfectionBurst() {
        return VfxSkill.builder("infection_burst", "感染爆发")
                .duration(76)
                // 预兆：身体表面渗出极细的黑雾，给玩家 0.5 秒反应时间
                .cue(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.CASTER, VfxEffects.INFECTION_BURST_OMEN,
                        0.9F, VfxLayerConfig.LAYER_EMITTER, 24)
                // 蓄力：液体向核心回流 + 能量环缓慢扩张
                .cue(10, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.INFECTION_BURST_CHARGE,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD, 34)
                .cue(14, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.INFECTION_BURST_CORE,
                        1.0F, VfxLayerConfig.LAYER_EMITTER, 30)
                // 静止 0.15～0.3 秒（9～18 tick）后爆发：第 44 tick
                .cue(44, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER, VfxEffects.INFECTION_BURST_BLAST,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_BEAM, 14)
                .cue(44, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER_GROUND, VfxEffects.INFECTION_BURST_SHOCKWAVE,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD, 20)
                // 残留：漂浮黑雾与液滴
                .cue(56, VfxSkill.Phase.RESIDUE, VfxSkill.Anchor.CASTER_GROUND, VfxEffects.INFECTION_BURST_RESIDUE,
                        1.0F, VfxLayerConfig.LAYER_EMITTER, 20)
                .build();
    }

    // ------------------------------------------------------------------
    // 02 恨意领域：常驻领域（各层都是无限时长，由 stop 事件结束）
    // ------------------------------------------------------------------
    private static VfxSkill buildHatredField() {
        return VfxSkill.builder("hatred_field", "恨意领域")
                .duration(40)
                .cue(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.FIELD_CENTER, VfxEffects.HATRED_FIELD_SEED,
                        1.0F, VfxLayerConfig.LAYER_EMITTER, 40)
                .cue(6, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.FIELD_CENTER, VfxEffects.HATRED_FIELD_CORE,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_POST, 0)
                .cue(6, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.FIELD_CENTER, VfxEffects.HATRED_FIELD_GROUND,
                        1.0F, VfxLayerConfig.LAYER_FIELD | VfxLayerConfig.LAYER_EMITTER, 0)
                .cue(10, VfxSkill.Phase.RESIDUE, VfxSkill.Anchor.FIELD_CENTER, VfxEffects.HATRED_FIELD_MOTES,
                        1.0F, VfxLayerConfig.LAYER_EMITTER, 0)
                .cue(14, VfxSkill.Phase.RESIDUE, VfxSkill.Anchor.FIELD_CENTER, VfxEffects.HATRED_FIELD_RIM,
                        1.0F, VfxLayerConfig.LAYER_TRAIL | VfxLayerConfig.LAYER_FIELD, 0)
                .build();
    }

    // ------------------------------------------------------------------
    // 03 黑潮：汇聚 → 地面爬行 → 抬升成浪墙 → 扑击 → 飞溅
    // ------------------------------------------------------------------
    private static VfxSkill buildBlackTide() {
        return VfxSkill.builder("black_tide", "黑潮")
                .duration(92)
                .cue(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.CASTER, VfxEffects.BLACK_TIDE_GATHER,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD, 28)
                // 黑潮沿地面向前爬：飞行中的液面才会拉出一条黏稠的液带
                .cueFlying(20, VfxSkill.Phase.CHARGE, VfxEffects.BLACK_TIDE_CREEP,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_TRAIL, 26)
                // 浪墙是「抬升之后向目标扑过去」，本身就在移动 —— 所以也用飞行指令，
                // 这样挂在它身上的液带才会真的拉出轨迹。
                .cueFlying(46, VfxSkill.Phase.BURST, VfxEffects.BLACK_TIDE_WALL,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_BEAM, 18)
                .cueFacing(60, VfxSkill.Phase.BURST, VfxSkill.Anchor.TARGET, VfxEffects.BLACK_TIDE_CRASH,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_BEAM, 20)
                .cueFacing(64, VfxSkill.Phase.RESIDUE, VfxSkill.Anchor.TARGET, VfxEffects.BLACK_TIDE_SPLASH,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_TRAIL, 24)
                .build();
    }

    // ------------------------------------------------------------------
    // 04 感染之矛：触手展开 → 摆动 → 锁定高亮 → 同时拉直齐射 → 命中
    // ------------------------------------------------------------------
    private static VfxSkill buildInfectionSpears() {
        return VfxSkill.builder("infection_spears", "感染之矛")
                .duration(110)
                .cueFacing(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.CASTER, VfxEffects.SPEARS_TENDRILS,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_TRAIL, 60)
                .cueFacing(28, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.SPEARS_LOCK,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD, 24)
                .cueFacing(52, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER, VfxEffects.SPEARS_VOLLEY,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_BEAM, 16)
                // 尖刺本体是「飞出去」的：用 cueFlying 让它沿技能方向从起点飞向目标点，
                // 这样挂在它身上的 Trail / AraTrail 才会真的拉出一条拖尾。
                .cueFlying(52, VfxSkill.Phase.BURST, VfxEffects.SPEARS_TRAIL,
                        1.0F, VfxLayerConfig.LAYER_TRAIL | VfxLayerConfig.LAYER_EMITTER, 30)
                .cueFacing(66, VfxSkill.Phase.RESIDUE, VfxSkill.Anchor.TARGET, VfxEffects.SPEARS_HIT,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD, 28)
                .build();
    }

    // ------------------------------------------------------------------
    // 05 血肉重构：创口 → 液体渗出 → 细丝连接 → 骨骼 → 肉体生长 → 甲壳硬化
    // ------------------------------------------------------------------
    private static VfxSkill buildFleshReconstruction() {
        return VfxSkill.builder("flesh_reconstruction", "血肉重构")
                .duration(120)
                .cue(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.CASTER, VfxEffects.RECONSTRUCTION_WOUND,
                        1.0F, VfxLayerConfig.LAYER_EMITTER, 20)
                .cue(10, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.RECONSTRUCTION_SINEW,
                        1.0F, VfxLayerConfig.LAYER_TRAIL | VfxLayerConfig.LAYER_EMITTER, 50)
                .cue(30, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER, VfxEffects.RECONSTRUCTION_GROWTH,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD, 60)
                .cue(86, VfxSkill.Phase.RESIDUE, VfxSkill.Anchor.CASTER, VfxEffects.RECONSTRUCTION_SHELL,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_POST, 30)
                .build();
    }

    // ------------------------------------------------------------------
    // 06 伪装爆裂：前 80% 极其克制，最后 20% 突然打开
    // ------------------------------------------------------------------
    private static VfxSkill buildMimicBurst() {
        return VfxSkill.builder("mimic_burst", "伪装爆裂")
                // 总时长 100 tick：前 80 tick 只有几乎看不见的抖动与裂纹
                .duration(100)
                .cue(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.CASTER, VfxEffects.MIMIC_CALM,
                        0.8F, VfxLayerConfig.LAYER_EMITTER, 80)
                .cue(44, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.MIMIC_CRACK,
                        0.9F, VfxLayerConfig.LAYER_EMITTER, 44)
                .cue(84, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER, VfxEffects.MIMIC_ERUPT,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD, 24)
                .cue(84, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER, VfxEffects.MIMIC_TENDRILS,
                        1.0F, VfxLayerConfig.LAYER_TRAIL | VfxLayerConfig.LAYER_EMITTER, 40)
                .build();
    }

    // ------------------------------------------------------------------
    // 07 感染传染：感染雾 → 连接线 → 感染流 → 抵达扩散
    // ------------------------------------------------------------------
    private static VfxSkill buildInfectionChain() {
        return VfxSkill.builder("infection_chain", "感染传染")
                .duration(96)
                .cue(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.CASTER, VfxEffects.CHAIN_MIST,
                        1.0F, VfxLayerConfig.LAYER_EMITTER, 36)
                .cue(8, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.CHAIN_LINK,
                        1.0F, VfxLayerConfig.LAYER_TRAIL | VfxLayerConfig.LAYER_BEAM, 40)
                // 感染流从 A 一路爬到 B：飞行中的拖尾才有“黏稠能量在移动”的观感
                .cueFlying(24, VfxSkill.Phase.BURST, VfxEffects.CHAIN_FLOW,
                        1.0F, VfxLayerConfig.LAYER_TRAIL | VfxLayerConfig.LAYER_EMITTER, 32)
                .cue(56, VfxSkill.Phase.RESIDUE, VfxSkill.Anchor.TARGET, VfxEffects.CHAIN_ARRIVAL,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD, 30)
                .build();
    }

    // ------------------------------------------------------------------
    // 08 黑色日蚀：压暗 → 黑球扩张 → 暗红环 → 地面阴影 → 巨大黑环扩散
    // ------------------------------------------------------------------
    private static VfxSkill buildBlackEclipse() {
        return VfxSkill.builder("black_eclipse", "黑色日蚀")
                .duration(180)
                .cue(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.CASTER, VfxEffects.ECLIPSE_DIM,
                        1.0F, VfxLayerConfig.LAYER_POST, 0)
                .cue(20, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.ECLIPSE_SPHERE,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD, 110)
                .cue(40, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.ECLIPSE_RIM,
                        1.0F, VfxLayerConfig.LAYER_TRAIL | VfxLayerConfig.LAYER_EMITTER, 90)
                .cue(60, VfxSkill.Phase.RESIDUE, VfxSkill.Anchor.CASTER_GROUND, VfxEffects.ECLIPSE_SHADOW,
                        1.0F, VfxLayerConfig.LAYER_FIELD | VfxLayerConfig.LAYER_EMITTER, 80)
                .cue(120, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER, VfxEffects.ECLIPSE_RING,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD | VfxLayerConfig.LAYER_POST, 60)
                .build();
    }

    // ------------------------------------------------------------------
    // 09 凝视：极少特效，重点在眼睛与屏幕
    // ------------------------------------------------------------------
    private static VfxSkill buildGaze() {
        return VfxSkill.builder("gaze", "凝视")
                .duration(150)
                .cue(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.CASTER, VfxEffects.GAZE_LOCK,
                        1.0F, VfxLayerConfig.LAYER_POST, 0)
                .cue(0, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.GAZE_EYE,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_POST, 140)
                .cue(132, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER, VfxEffects.GAZE_BLINK,
                        1.0F, VfxLayerConfig.LAYER_POST, 18)
                .build();
    }

    // ------------------------------------------------------------------
    // 10 感染神经网络：神经线缓慢出现 → 脉冲流动 → 全体收缩 → 核心高亮 → 全场爆发
    // ------------------------------------------------------------------
    private static VfxSkill buildNeuralNetwork() {
        return VfxSkill.builder("neural_network", "感染神经网络")
                .duration(240)
                .cue(0, VfxSkill.Phase.OMEN, VfxSkill.Anchor.CASTER, VfxEffects.NETWORK_STRANDS,
                        1.0F, VfxLayerConfig.LAYER_TRAIL | VfxLayerConfig.LAYER_EMITTER, 200)
                .cue(60, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.NETWORK_PULSE,
                        1.0F, VfxLayerConfig.LAYER_TRAIL | VfxLayerConfig.LAYER_BEAM, 120)
                .cue(150, VfxSkill.Phase.CHARGE, VfxSkill.Anchor.CASTER, VfxEffects.NETWORK_CONTRACT,
                        1.0F, VfxLayerConfig.LAYER_FIELD | VfxLayerConfig.LAYER_TRAIL, 50)
                .cue(196, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER, VfxEffects.NETWORK_CORE,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_POST, 44)
                .cue(200, VfxSkill.Phase.BURST, VfxSkill.Anchor.CASTER_GROUND, VfxEffects.NETWORK_DETONATION,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_FIELD
                                | VfxLayerConfig.LAYER_POST, 40)
                .cue(206, VfxSkill.Phase.RESIDUE, VfxSkill.Anchor.CASTER, VfxEffects.NETWORK_SHARDS,
                        1.0F, VfxLayerConfig.LAYER_EMITTER | VfxLayerConfig.LAYER_TRAIL, 34)
                .build();
    }
}
