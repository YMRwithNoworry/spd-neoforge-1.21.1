package com.example.spd.client.vfx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * 一个技能的 VFX 编排表（client-only）。
 *
 * <p>把「技能在视觉上由哪些 {@code .fx}、在什么时刻出现、挂在哪儿」全部收敛成数据，
 * 这样加技能不用改播放代码，调演出只改这张表。每个技能都遵守统一的四段结构：</p>
 *
 * <pre>
 *   OMEN（预兆）→ CHARGE（蓄力）→ BURST（爆发）→ RESIDUE（残留）
 * </pre>
 *
 * <p>任何一段都可以省略，但<b>不允许</b>从第 0 秒直接跳到爆发——那是“廉价粒子乱炸”的根源。</p>
 */
public final class VfxSkill {

    /** 演出阶段。 */
    public enum Phase {
        /** 预兆：给玩家反应时间的极弱信号。 */
        OMEN,
        /** 蓄力：能量向核心回流、体积扩大、光变亮。 */
        CHARGE,
        /** 爆发：短时间高亮 + 冲击波。 */
        BURST,
        /** 残留：漂散的黑雾与液滴。 */
        RESIDUE
    }

    /** 锚点：特效挂在什么地方。 */
    public enum Anchor {
        /** 施法者实体（每 tick 跟随其位置/朝向）。 */
        CASTER,
        /** 施法者的脚下地面。 */
        CASTER_GROUND,
        /** 技能起点（服务端下发的世界坐标，静止）。 */
        ORIGIN,
        /** 技能方向的前方目标点。 */
        TARGET,
        /** 领域中心（恨意领域这类持续技能）。 */
        FIELD_CENTER
    }

    /** 一条演出指令。 */
    public record Cue(
            int startTick,
            Phase phase,
            Anchor anchor,
            ResourceLocation fx,
            float scale,
            int layer,
            int lengthTicks,
            boolean followCasterRotation) {

        public boolean infinite() {
            return lengthTicks <= 0;
        }

        public int endTick() {
            return infinite() ? Integer.MAX_VALUE : startTick + lengthTicks;
        }
    }

    private final String id;
    private final String displayName;
    private final int durationTicks;
    private final List<Cue> cues;
    private final String sound;

    private VfxSkill(String id, String displayName, int durationTicks, List<Cue> cues, String sound) {
        this.id = id;
        this.displayName = displayName;
        this.durationTicks = durationTicks;
        this.cues = List.copyOf(cues);
        this.sound = sound;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public int durationTicks() {
        return durationTicks;
    }

    public List<Cue> cues() {
        return cues;
    }

    public String sound() {
        return sound;
    }

    public boolean hasPhase(Phase phase) {
        for (Cue cue : cues) {
            if (cue.phase() == phase) {
                return true;
            }
        }
        return false;
    }

    /** 这条技能在这一 tick 应该触发哪些指令。 */
    public List<Cue> cuesAt(int tick) {
        List<Cue> result = new ArrayList<>(2);
        for (Cue cue : cues) {
            if (cue.startTick() == tick) {
                result.add(cue);
            }
        }
        return result;
    }

    public static Builder builder(String id, String displayName) {
        return new Builder(id, displayName);
    }

    /** 编排表构造器。 */
    public static final class Builder {
        private final String id;
        private final String displayName;
        private final List<Cue> cues = new ArrayList<>();
        private int durationTicks = 40;
        private String sound;

        private Builder(String id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public Builder duration(int ticks) {
            this.durationTicks = ticks;
            return this;
        }

        public Builder sound(@Nullable String soundId) {
            this.sound = soundId;
            return this;
        }

        public Builder cue(
                int startTick,
                Phase phase,
                Anchor anchor,
                ResourceLocation fx,
                float scale,
                int layer,
                int lengthTicks) {
            cues.add(new Cue(startTick, phase, anchor, fx, scale, layer, lengthTicks, false));
            return this;
        }

        /** 让特效跟随施法者朝向（派生的朝向型技能用）。 */
        public Builder cueFacing(
                int startTick,
                Phase phase,
                Anchor anchor,
                ResourceLocation fx,
                float scale,
                int layer,
                int lengthTicks) {
            cues.add(new Cue(startTick, phase, anchor, fx, scale, layer, lengthTicks, true));
            return this;
        }

        public VfxSkill build() {
            return new VfxSkill(id, displayName, durationTicks, cues, sound);
        }
    }
}
