package com.example.spd.entity.ai;

/**
 * 感染末影人（怨骸末影）仇恨 AI 的<b>全部可调参数</b>。
 *
 * <p>为什么单列一个类：这套 AI 的行为几乎全是"数值 → 手感"的映射（仇恨阈值、瞬移冷却、
 * 凝视时长、逃跑预测距离……），散在 1500 行的实体类里改一个数要翻半天。这里按
 * <b>仇恨 / 凝视 / 瞬移 / 追杀 / 暴走 / 性能</b>分组，每组带一段说明；
 * 实体只读这里的常量，不再自己写魔数。</p>
 *
 * <p><b>调参约定</b>：凡是以 {@code _TICKS} 结尾的都是 tick（20 tick = 1 秒），
 * 以 {@code _RANGE} 结尾的都是格，以 {@code _CHANCE} 结尾的都是 0～1 的概率。
 * 暴走（{@link #ENRAGE_HEALTH_FRACTION} 以下）与垂死（{@link #DESPERATE_HATRED} 以上）
 * 会对下面这些基础值做倍率缩放，倍率在本类末尾单独一组。</p>
 */
public final class HatredProfile {

    private HatredProfile() {
    }

    // ================= 仇恨系统 =================

    /** 开局对"看得见的活物"给的基础仇恨：只比 0 大一点，靠距离与视线慢慢累积。 */
    public static final double BASE_HOSTILITY = 2.0D;

    /** 每格距离扣多少仇恨（近的比远的高）。仇恨<b>不是</b>纯距离函数，只是距离参与打分。 */
    public static final double DISTANCE_PENALTY_PER_BLOCK = 0.6D;

    /** 每 tick 看见目标累积的仇恨（视线 + 未隐藏）。约 4 秒把 {@link #HUNT_THRESHOLD} 堆满。 */
    public static final double VISIBLE_GAIN_PER_TICK = 0.25D;

    /** 被打一下的固定仇恨基数：这是"被攻击会显著增加仇恨"的主项。 */
    public static final double HURT_BASE_HATRED = 40.0D;

    /** 被打时按伤害额外折算的仇恨（每点伤害），实现"伤害越高仇恨越多"。 */
    public static final double HURT_HATRED_PER_DAMAGE = 6.0D;

    /**
     * 附近有生物死亡时，仇恨乘以这个系数。
     *
     * <p>由 {@code GrievewraithHatredEvents} 在 {@code LivingDeathEvent} 里调用
     * {@link #onNearbyDeath()} 施加 —— 需求里的"附近生物死亡时提高攻击欲望"。</p>
     */
    public static final double NEARBY_DEATH_HATRED_MULTIPLIER = 1.35D;

    /** 附近生物死亡时叠加的固定仇恨。 */
    public static final double NEARBY_DEATH_BONUS = 12.0D;

    /** 目标死亡时额外奖励的仇恨（"它杀了我盯上的东西"），转移给下一个目标。 */
    public static final double TARGET_DEATH_BONUS = 25.0D;

    /**
     * 仇恨自然衰减的等待时间（tick）。
     *
     * <p>需求原文："仇恨值在短时间内不会自然消失"。所以这里不是"每秒衰减"，而是
     * <b>先静默 {@value} tick（约 15 秒）完全不衰减</b>，之后才按
     * {@link #HATRED_DECAY_PER_TICK} 慢慢掉。目标一旦重新出现在视线里，计时立刻重置。</p>
     */
    public static final int HATRED_HOLD_TICKS = 300;

    /** 静默期之后的衰减速度（每 tick）。按此速度从满仇恨掉到 0 还要约 20 秒。 */
    public static final double HATRED_DECAY_PER_TICK = 0.5D;

    /** 仇恨上限（防止长时间战斗把数值堆到无意义的大数）。 */
    public static final double MAX_HATRED = 400.0D;

    /** 达到这个仇恨就进入"狂热追杀"（HUNT）：不再被距离轻易甩掉。 */
    public static final double HUNT_THRESHOLD = 30.0D;

    /** 达到这个仇恨进入 ENRAGED（狂怒）。 */
    public static final double ENRAGE_THRESHOLD = 90.0D;

    /** 达到这个仇恨进入 DESPERATE（垂死反扑：不计代价）。 */
    public static final double DESPERATE_HATRED = 180.0D;

    /**
     * 目标跑出该距离后<b>不</b>立刻丢目标，而是只降仇恨（"如果目标逃跑，不应快速丢失目标"）。
     * 真正解除锁定要等仇恨自然衰减到 0。
     */
    public static final double LEASH_RANGE = 40.0D;

    // ================= 目标扫描 =================

    /** 目标扫描间隔（tick）。相位用实体 id 错开，避免一群末影人同 tick 扫描。 */
    public static final int SCAN_INTERVAL_TICKS = 10;

    /** 扫描的横向半径（格）。比 FOLLOW_RANGE 略大一点，让"仇恨范围"受暴走影响。 */
    public static final double SCAN_RANGE = 24.0D;

    /** 扫描盒的垂直半径（格）：避免把查询盒膨胀成 48 格高的柱体。 */
    public static final double SCAN_VERTICAL_RANGE = 10.0D;

    /** 同一目标被锁定时，其他候选至少要高出这么多仇恨才会被换掉（防止目标抖动）。 */
    public static final double SWITCH_TARGET_MARGIN = 25.0D;

    // ================= 锁定凝视（TARGET_LOCK / STARE） =================

    /** 锁定凝视时长范围（tick）：需求给的 0.2～0.6 秒。 */
    public static final int LOCK_MIN_TICKS = 4;
    public static final int LOCK_MAX_TICKS = 12;

    /** 近距离"仇恨注视"时长范围（tick）：需求给的 0.5～1.5 秒，随后突然瞬移或攻击。 */
    public static final int STARE_MIN_TICKS = 10;
    public static final int STARE_MAX_TICKS = 30;

    /** 触发近距离注视的最大距离（格）。 */
    public static final double STARE_RANGE = 6.0D;

    /** 注视期间身体抖动幅度（格/tick），做得极小 —— 需求要"轻微抖动"，不是原地乱晃。 */
    public static final double STARE_TREMBLE = 0.012D;

    /** 注视期间每隔多少 tick 播一次低沉扭曲的末影人声音。 */
    public static final int STARE_SOUND_INTERVAL_TICKS = 8;

    /** 注视期间给目标挂"怨念侵蚀"的距离（格）：贴脸对瞪才开始侵蚀。 */
    public static final double STARE_EROSION_RANGE = 4.0D;

    // ================= 瞬移 =================

    /** 追击瞬移：目标在视线的这个距离之外时才考虑拦截。 */
    public static final double CHASE_BLINK_MIN_RANGE = 4.0D;
    public static final double CHASE_BLINK_MAX_RANGE = 24.0D;

    /** 侧翼瞬移：落在目标左 / 右侧的距离（格）。 */
    public static final double FLANK_OFFSET = 2.5D;

    /** 背刺瞬移：落在目标背后的距离（格）。 */
    public static final double BACKSTAB_OFFSET = 1.6D;

    /** 背刺概率（基础值）。暴走时按 {@link #ENRAGED_BACKSTAB_MULTIPLIER} 放大。 */
    public static final double BACKSTAB_CHANCE = 0.3D;

    /** 侧翼瞬移概率（其余概率给追击拦截）。 */
    public static final double FLANK_CHANCE = 0.3D;

    /** 瞬移后多久可以再瞬移（tick）。这是"不会无限瞬移"的硬闸。 */
    public static final int BLINK_COOLDOWN_TICKS = 40;

    /** 连续瞬移的额外递增冷却（tick）：每连一次多加这么多，避免刷屏式瞬移。 */
    public static final int BLINK_CHAIN_PENALTY_TICKS = 10;

    /** 连到这个次数后强制走一次近战（不再瞬移），强制"接近 → 打 → 拉开"的节奏。 */
    public static final int BLINK_CHAIN_LIMIT = 3;

    /** 预测量：按目标当前速度乘多少倍去算拦截点（1.0 = 直接落在目标当前位置）。 */
    public static final double INTERCEPT_LEAD = 1.2D;

    /** 拦截点最多往前推多少格（防止目标高速移动时把落点甩到天边）。 */
    public static final double INTERCEPT_MAX_LEAD_BLOCKS = 12.0D;

    /** 远距离追击瞬移的最大距离（格）：目标跑太远时的一次性拉近。 */
    public static final double LONG_RANGE_BLINK = 32.0D;

    /** 触发远距离追击瞬移的距离下限（格）。 */
    public static final double LONG_RANGE_BLINK_TRIGGER = 20.0D;

    /** 远距离瞬移的独立冷却（tick），比普通瞬移长得多。 */
    public static final int LONG_RANGE_BLINK_COOLDOWN_TICKS = 160;

    // ================= 躲避瞬移（EVADE） =================

    /** 单次受伤达到最大生命值的这个比例时，触发躲避瞬移。 */
    public static final float EVADE_DAMAGE_FRACTION = 0.12F;

    /** 躲避瞬移的冷却（tick）。 */
    public static final int EVADE_COOLDOWN_TICKS = 100;

    /** 躲避瞬移落点距离目标的距离（格）。 */
    public static final double EVADE_DISTANCE = 8.0D;

    // ================= 追杀 / 走位 =================

    /** 未能接近目标多久后提高仇恨等级（tick）。 */
    public static final int STALL_HATRED_INTERVAL_TICKS = 100;

    /** 每次"长时间无法接近"叠加的仇恨。 */
    public static final double STALL_HATRED_BONUS = 8.0D;

    /** 连续攻击失败几次后改变接近角度（而不是一直直线追）。 */
    public static final int FAILED_ATTACK_LIMIT = 3;

    /** 改变接近角度时绕行的横向偏移（格）。 */
    public static final double CIRCLE_OFFSET = 4.0D;

    /** 近战命中后主动拉开距离的时长（tick）：形成"打一下 → 退开 → 再来"的节奏。 */
    public static final int RETREAT_AFTER_HIT_TICKS = 12;

    /** 打完主动后撤的目标距离（格）。 */
    public static final double RETREAT_DISTANCE = 4.0D;

    /** 拉开时的后退速度修正。 */
    public static final double RETREAT_SPEED = 1.15D;

    /** 追击移动速度修正（交给 MeleeAttackGoal）。 */
    public static final double HUNT_SPEED = 1.3D;

    // ================= 暴走 / 垂死倍率 =================

    /** 生命低于这个比例进入"仇恨暴走"（需求：30%）。 */
    public static final float ENRAGE_HEALTH_FRACTION = 0.3F;

    /** 暴走后的移动速度倍率。 */
    public static final double ENRAGED_SPEED_MULTIPLIER = 1.35D;

    /** 暴走后的攻击速度倍率（把攻击冷却按这个倍数缩短）。 */
    public static final double ENRAGED_ATTACK_SPEED_MULTIPLIER = 1.5D;

    /** 暴走后的瞬移冷却倍率（越小越频繁）。 */
    public static final double ENRAGED_BLINK_COOLDOWN_MULTIPLIER = 0.5D;

    /** 暴走后的仇恨获取倍率（"越受伤越恨"）。 */
    public static final double ENRAGED_HATRED_GAIN_MULTIPLIER = 1.5D;

    /** 暴走后的背刺概率倍率。 */
    public static final double ENRAGED_BACKSTAB_MULTIPLIER = 1.8D;

    /** 暴走后的扫描范围倍率（仇恨范围增加）。 */
    public static final double ENRAGED_SCAN_RANGE_MULTIPLIER = 1.25D;

    /** 垂死状态下瞬移冷却的额外倍率。 */
    public static final double DESPERATE_BLINK_COOLDOWN_MULTIPLIER = 0.6D;

    /** 垂死状态下移动速度的额外倍率。 */
    public static final double DESPERATE_SPEED_MULTIPLIER = 1.2D;

    /** 垂死状态下不会再后退（放弃防守）。 */
    public static final boolean DESPERATE_NEVER_RETREAT = true;

    // ================= 性能 =================

    /**
     * 同一 tick 内最多允许预留多少只末影人做"落点搜索"。
     *
     * <p>落点搜索每次要试最多十几个候选点，每个候选点又是数次方块查询；一群末影人同时开搜
     * 会在同一 tick 里堆出上千次方块读取。这个预算表让它们错开：拿不到预算就下一 tick 再试，
     * 玩家侧完全看不出差别。</p>
     */
    public static final int TELEPORT_SEARCH_BUDGET_PER_TICK = 2;

    /** 落点搜索最多尝试多少个候选点（硬上限，避免极端地形下的长时间扫描）。 */
    public static final int TELEPORT_MAX_CANDIDATES = 18;
}
