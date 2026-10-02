package com.example.spd.entity.ai;

/**
 * 感染末影人仇恨 AI 的状态机。
 *
 * <p>状态只描述"它现在打算做什么"，具体的移动 / 攻击仍然交给原版的 Goal（寻路、
 * {@code MeleeAttackGoal}、{@code randomTeleport}），这样才能复用原版那套已经调好的手感，
 * 而不是自己写一套寻路。</p>
 *
 * <p><b>转移条件</b>（完整图见 {@code GrievewraithEntity#tickHatredBrain}）：</p>
 * <pre>
 * IDLE ──扫描到候选──▶ TARGET_SCAN ──选中最恨的──▶ TARGET_LOCK
 *   ▲                                                  │
 *   │                                              凝视 0.2～0.6s
 *   │                                                  ▼
 *   │                                               STARE ──▶ CHASE
 *   │                                                │         │
 *   │                                    近距离注视 0.5～1.5s   ├─▶ POSITIONING（绕行 / 拦截）
 *   │                                                          ├─▶ TELEPORT_ATTACK（瞬移打击）
 *   │                                                          ├─▶ MELEE_ATTACK（原版近战）
 *   │                                                          └─▶ EVADE（受伤后拉开）
 *   │
 *   └────仇恨衰减到 0──── ENRAGED ──生命 &lt; 30% 或仇恨极高──→ DESPERATE
 * </pre>
 *
 * <p>ENRAGED / DESPERATE 不是独立的"行为状态"，而是<b>叠加层</b>：它们同时改变上面的基础状态
 * 的阈值（速度、瞬移冷却、背刺概率……），因此 {@link #isCombatState()} 与
 * {@link #isRageLayer()} 是两个不同的问题，不要混用。</p>
 */
public enum GrievewraithState {

    /** 没有任何线索：发呆、游荡，只做低频扫描。 */
    IDLE,
    /** 正在扫描候选：已经看见"有东西"，但还没决定恨谁。 */
    TARGET_SCAN,
    /** 已选中目标，正在锁定凝视（0.2～0.6 秒，站定 + 转身 + 音效）。 */
    TARGET_LOCK,
    /** 近距离的仇恨注视：面向目标、轻微抖动、低沉声音，0.5～1.5 秒后突然动手。 */
    STARE,
    /** 常规追杀：寻路接近，必要时用瞬移拦截。 */
    CHASE,
    /** 走位：绕行 / 抢占目标前方 / 阻断逃跑路线（连续打不中或目标绕圈时）。 */
    POSITIONING,
    /** 正在执行一次"瞬移 → 立刻攻击"的压迫动作。 */
    TELEPORT_ATTACK,
    /** 贴身近战（原版 MeleeAttackGoal 在跑）。 */
    MELEE_ATTACK,
    /** 受到较高伤害后主动拉开距离（躲连续输出）。 */
    EVADE,
    /** 狂怒层：生命 < 30% 或仇恨高，全面加速。 */
    ENRAGED,
    /** 垂死层：仇恨极高，不再后退、瞬移更频繁。 */
    DESPERATE;

    /** 是否属于"已经锁定了某个目标在打"的状态（用于判断要不要维持目标）。 */
    public boolean isCombatState() {
        return switch (this) {
            case TARGET_LOCK, STARE, CHASE, POSITIONING, TELEPORT_ATTACK, MELEE_ATTACK, EVADE -> true;
            default -> false;
        };
    }

    /** 是否是叠加在战斗状态之上的"愤怒层"。 */
    public boolean isRageLayer() {
        return this == ENRAGED || this == DESPERATE;
    }
}
