package com.example.spd.entity.ai;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/**
 * 感染末影人的<b>仇恨值</b>：一套独立于"距离 / 原版目标 AI"的敌意累积模型。
 *
 * <p>为什么不能只用 {@code FOLLOW_RANGE}：原版的目标 AI 是"看不见就丢、跑远就丢、目标死了就丢"，
 * 表现成一只普通的强化末影人。需求要的是"<b>它在恨我</b>"，所以敌意必须是一个独立、会累积、
 * 短时间不掉、并且能跨目标保留的量。</p>
 *
 * <p>累积来源（全部通过本类的方法进入，实体只负责决定"什么时候算"）：</p>
 * <ul>
 *   <li>{@link #onVisible()} —— 看得见目标时缓慢累积（不是一看见就满）；</li>
 *   <li>{@link #onHurt} —— <b>被攻击时大幅累积</b>，且伤害越高加得越多；</li>
 *   <li>{@link #onNearbyDeath()} —— 附近有生物死亡时累积（需求里的"提高攻击欲望"）；</li>
 *   <li>{@link #onStalled()} —— 长时间接近不了目标时累积（防止"绕柱子绕到它放弃"）。</li>
 * </ul>
 *
 * <p>衰减规则（需求："仇恨值在短时间内不会自然消失"）：累积之后先进入
 * {@link HatredProfile#HATRED_HOLD_TICKS} tick 的<b>静默期，完全不衰减</b>；
 * 静默期过后才按 {@link HatredProfile#HATRED_DECAY_PER_TICK} 慢慢掉。
 * 任何一次新的累积都会把静默期重新填满，所以"边追边打"的仇恨永远不会掉。</p>
 *
 * <p>阈值（{@link HatredProfile}）把仇恨映射到行为：{@code HUNT_THRESHOLD} 以上进入狂热追杀、
 * {@code ENRAGE_THRESHOLD} 以上进入狂怒层、{@code DESPERATE_HATRED} 以上进入垂死层。
 * 「目标跑远」<b>不</b>直接清空仇恨，只是停止累积 —— 正是需求要的"逃跑不应快速丢失目标"。</p>
 */
public final class HatredTracker {

    /** 当前仇恨值。 */
    private double hatred;

    /** 静默期剩余 tick：大于 0 时不衰减。 */
    private int holdTicks;

    /** 狂怒剩余 tick（目标杀了别的生物时被点燃的"短时间暴怒"）。 */
    private int rageTicks;

    /** 附近死亡累计的"死亡脉冲"计数（在 {@link #tick()} 里自然消退）。 */
    private int deathPulse;

    private static final String NBT_HATRED = "SpdHatred";
    private static final String NBT_HOLD = "SpdHatredHold";

    public double value() {
        return this.hatred;
    }

    /** 是否达到了某个仇恨阈值。 */
    public boolean atLeast(double threshold) {
        return this.hatred >= threshold;
    }

    public boolean isHunting() {
        return this.hatred >= HatredProfile.HUNT_THRESHOLD;
    }

    /** 是否处于狂怒（仇恨够高，或被"目标杀了别的生物"临时点燃）。 */
    public boolean isEnraged() {
        return this.rageTicks > 0 || this.hatred >= HatredProfile.ENRAGE_THRESHOLD;
    }

    /** 是否处于垂死反扑（仇恨极高）。 */
    public boolean isDesperate() {
        return this.hatred >= HatredProfile.DESPERATE_HATRED;
    }

    public boolean isRaging() {
        return this.rageTicks > 0;
    }

    /**
     * 累积仇恨。
     *
     * @param amount         基础增量
     * @param gainMultiplier 外部倍率（例如暴走状态下的 {@code ENRAGED_HATRED_GAIN_MULTIPLIER}）
     */
    public void add(double amount, double gainMultiplier) {
        if (amount <= 0.0D) {
            return;
        }
        this.hatred = Math.min(HatredProfile.MAX_HATRED, this.hatred + amount * Math.max(1.0D, gainMultiplier));
        refreshHold();
    }

    /** 看得见目标：缓慢累积。 */
    public void onVisible(double gainMultiplier) {
        add(HatredProfile.VISIBLE_GAIN_PER_TICK, gainMultiplier);
    }

    /**
     * 被打：固定基数 + 按伤害折算，实现"被攻击会显著增加仇恨"与"伤害越高仇恨越多"。
     *
     * @param damage 实际造成的伤害点数
     */
    public void onHurt(float damage, double gainMultiplier) {
        add(HatredProfile.HURT_BASE_HATRED + Math.max(0.0F, damage) * HatredProfile.HURT_HATRED_PER_DAMAGE, gainMultiplier);
        // 被打是最强的仇恨来源：静默期额外加长，确保"刚挨完打就别想甩掉它"。
        refreshHold();
    }

    /** 附近有生物死亡：乘以倍率并叠固定值。 */
    public void onNearbyDeath() {
        this.deathPulse = Math.min(4, this.deathPulse + 1);
        this.hatred = Math.min(
                HatredProfile.MAX_HATRED,
                this.hatred * HatredProfile.NEARBY_DEATH_HATRED_MULTIPLIER + HatredProfile.NEARBY_DEATH_BONUS * this.deathPulse);
        refreshHold();
    }

    /** 长时间无法接近目标（绕柱子、被墙挡住）：慢慢加恨，进入更激进的追杀。 */
    public void onStalled() {
        add(HatredProfile.STALL_HATRED_BONUS, 1.0D);
    }

    /** 自己盯着的目标被别人杀了：把恨意转移给"抢了猎物的人"。 */
    public void onTargetLost(double bonus) {
        add(bonus, 1.0D);
    }

    /** 点燃一小段狂怒（"目标杀了其他生物"这条特殊事件）。 */
    public void enterRage(int ticks) {
        this.rageTicks = Math.max(this.rageTicks, ticks);
    }

    /** 解除锁定：清空仇恨（只在"确实该放弃了"时调用，例如目标换维度 / 实体被移除）。 */
    public void clear() {
        this.hatred = 0.0D;
        this.holdTicks = 0;
        this.deathPulse = 0;
    }

    /** 每 tick 推进：静默期倒计时与衰减。 */
    public void tick() {
        if (this.rageTicks > 0) {
            this.rageTicks--;
        }
        if (this.holdTicks > 0) {
            this.holdTicks--;
            // 静默期内完全不衰减 —— 这就是"仇恨短时间内不会自然消失"。
            return;
        }
        if (this.deathPulse > 0 && this.hatred < HatredProfile.HUNT_THRESHOLD) {
            this.deathPulse = 0;
        }
        this.hatred = Math.max(0.0D, this.hatred - HatredProfile.HATRED_DECAY_PER_TICK);
    }

    /** 把静默期重新填满（任何一次新的敌意事件都会调用）。 */
    private void refreshHold() {
        this.holdTicks = HatredProfile.HATRED_HOLD_TICKS;
    }

    /** 供调试与自检读取：当前处于哪一档。 */
    public Tier tier() {
        if (isDesperate()) {
            return Tier.DESPERATE;
        }
        if (isEnraged()) {
            return Tier.ENRAGED;
        }
        if (isHunting()) {
            return Tier.HUNT;
        }
        return Tier.CALM;
    }

    /** 仇恨档位（与 {@code GrievewraithState} 的愤怒层一一对应，便于日志与自检）。 */
    public enum Tier {
        CALM,
        HUNT,
        ENRAGED,
        DESPERATE
    }

    public void save(CompoundTag tag) {
        tag.putDouble(NBT_HATRED, this.hatred);
        tag.putInt(NBT_HOLD, this.holdTicks);
    }

    public void load(CompoundTag tag) {
        this.hatred = Mth.clamp(tag.getDouble(NBT_HATRED), 0.0D, HatredProfile.MAX_HATRED);
        this.holdTicks = Math.max(0, tag.getInt(NBT_HOLD));
    }
}
