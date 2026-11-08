package com.example.spd.difficulty;

/**
 * SPD 模组自身的世界难度，与 MC 原版的和平 / 简单 / 普通 / 困难<b>无关</b>。
 *
 * <p>五档的全部数值都写在这一个枚举里，是「这模组有多难」的唯一真相来源。<b>普通档刻意等于本功能
 * 落地前的源码数值</b>，所以已有存档与既有平衡不受影响；另外四档都以它为基准整体缩放。</p>
 *
 * <p>档位按世界保存于 {@code spdDifficulty} 游戏规则；旧版本的私有存档值会在首次加载时迁移。</p>
 *
 * <p>各档目前接在五处，消费点见 {@link SpdDifficultyEvents} 与各调用处：</p>
 * <ul>
 *   <li>怪物生命 / 攻击力倍率 —— 覆盖全部 {@code spd} 命名空间下的怪物（含觉醒态）；</li>
 *   <li>自然生成率 —— 简单档下调、最难档上调（只作用于自然生成，刷怪蛋 / 刷怪笼不受影响）；</li>
 *   <li>怨骸转化：击杀模组外生物时是否把它们变成感染生物，以及附近转化产物的上限；</li>
 *   <li>爬噬者融合：融合概率与进化所需的融合次数；</li>
 *   <li>怨骸末影：对视处决时长与「怨念侵蚀」的起步 / 加深节奏。</li>
 * </ul>
 *
 * <p><b>数值约束</b>：{@link #gazeErosionStartTicks()} 与 {@link #gazeErosionStepTicks()} 必须是
 * <b>偶数</b>。对视计时按 {@code GAZE_CHECK_INTERVAL_TICKS}（2 tick）累加，因此「已对视 tick 数」
 * 永远是偶数，奇数会让那个 {@code % 步长 == 0} 的判断永远不成立 —— 侵蚀要么根本不出现，要么节奏乱掉。</p>
 */
public enum SpdDifficulty {

    /** 超简单：连怨骸转化都关掉，怪又弱又稀，对视三秒才动手。 */
    VERY_EASY(
            "very_easy", "超简单",
            0.6D, 0.5D, 0.4F,
            0, 0.15F, 5,
            60, 40, 40),

    /** 有点简单：怪弱一些、稀一些，感染链还在但慢。 */
    EASY(
            "easy", "有点简单",
            0.8D, 0.75D, 0.7F,
            8, 0.2F, 4,
            80, 30, 30),

    /** 普通：与加难度之前的源码完全一致。 */
    NORMAL(
            "normal", "普通",
            1.0D, 1.0D, 1.0F,
            16, 0.3F, 3,
            100, 20, 20),

    /** 有点难：怪更硬更疼，感染链更快，对视挨得更久。 */
    HARD(
            "hard", "有点难",
            1.4D, 1.5D, 1.0F,
            32, 0.5F, 2,
            140, 16, 14),

    /**
     * 这他妈是给人玩的吗：数值全部拉满的玩笑档。
     *
     * <p>怪 2.5 倍血、2.5 倍攻击，<b>自然生成还翻倍</b>（唯一一档生成率上调）；转化上限翻到 64、
     * 融合概率 0.8 且<b>融合一次就进化</b>；对视要盯满 10 秒，而侵蚀从第 10 tick 就开始，
     * 基本等于「看一眼就被剥一层皮」。留这一档是为了让「最难关卡」真的是最难关卡，
     * 而不是又一个有点难。</p>
     */
    INHUMAN(
            "inhuman", "这他妈是给人玩的吗",
            2.5D, 2.5D, 2.0F,
            64, 0.8F, 1,
            200, 10, 8);

    /** Stable textual ID used by commands and retained for legacy save migration. */
    private final String id;

    /**
     * 中文名，<b>只用于命令解析与补全</b>。
     *
     * 中文名仅用于命令解析与补全；不用翻译结果解析，避免专用服务器缺少客户端语言包时失效。
     */
    private final String chineseName;

    private final double mobHealthMultiplier;
    private final double mobDamageMultiplier;
    private final float spawnRateMultiplier;

    /** 附近已有多少只转化产物时停止转化；{@code <= 0} 表示这一档<b>关闭怨骸转化</b>。 */
    private final int nearbyConversionCap;

    private final float crawlerFusionChance;
    private final int crawlerFusionsToEvolve;

    private final int gazeExecuteTicks;
    private final int gazeErosionStartTicks;
    private final int gazeErosionStepTicks;

    SpdDifficulty(
            String id,
            String chineseName,
            double mobHealthMultiplier,
            double mobDamageMultiplier,
            float spawnRateMultiplier,
            int nearbyConversionCap,
            float crawlerFusionChance,
            int crawlerFusionsToEvolve,
            int gazeExecuteTicks,
            int gazeErosionStartTicks,
            int gazeErosionStepTicks) {
        this.id = id;
        this.chineseName = chineseName;
        this.mobHealthMultiplier = mobHealthMultiplier;
        this.mobDamageMultiplier = mobDamageMultiplier;
        this.spawnRateMultiplier = spawnRateMultiplier;
        this.nearbyConversionCap = nearbyConversionCap;
        this.crawlerFusionChance = crawlerFusionChance;
        this.crawlerFusionsToEvolve = crawlerFusionsToEvolve;
        this.gazeExecuteTicks = gazeExecuteTicks;
        this.gazeErosionStartTicks = gazeErosionStartTicks;
        this.gazeErosionStepTicks = gazeErosionStepTicks;
    }

    /** 建世界与旧存档都没有指定档位时的默认值。 */
    public static SpdDifficulty defaultDifficulty() {
        return NORMAL;
    }

    /**
     * 各档 {@link #crawlerFusionsToEvolve()} 的最大值。
     *
     * <p>融合次数会被写进 NBT 并在读档时 clamp，而存档里的次数是在<b>当时那一档</b>下攒的：
     * 从「超简单（5 次才进化）」调回普通档时，一只已经融了 4 次的爬噬者不能因为上界变成 3
     * 就被抹掉进度，所以 clamp 的上界必须取全档最大值而不是当前档的值。</p>
     */
    public static int maxFusionsToEvolve() {
        int max = 0;
        for (SpdDifficulty difficulty : values()) {
            max = Math.max(max, difficulty.crawlerFusionsToEvolve);
        }
        return max;
    }

    public String id() {
        return this.id;
    }

    /** 中文名（命令解析用，见 {@link #chineseName} 字段的说明）。 */
    public String chineseName() {
        return this.chineseName;
    }

    /** Stable integer stored in the {@code spdDifficulty} game rule. */
    public int gameRuleValue() {
        return switch (this) {
            case VERY_EASY -> 0;
            case EASY -> 1;
            case NORMAL -> 2;
            case HARD -> 3;
            case INHUMAN -> 4;
        };
    }

    /** Resolves a game-rule integer; invalid values return {@code null}. */
    public static SpdDifficulty byGameRuleValue(int value) {
        return switch (value) {
            case 0 -> VERY_EASY;
            case 1 -> EASY;
            case 2 -> NORMAL;
            case 3 -> HARD;
            case 4 -> INHUMAN;
            default -> null;
        };
    }

    public double mobHealthMultiplier() {
        return this.mobHealthMultiplier;
    }

    public double mobDamageMultiplier() {
        return this.mobDamageMultiplier;
    }

    /** 自然生成率倍率：{@code < 1} 变稀、{@code 1} 不变、{@code > 1} 变密。 */
    public float spawnRateMultiplier() {
        return this.spawnRateMultiplier;
    }

    /**
     * 转化上限：尸体附近已有的<b>转化产物</b>（被打上 {@code spd_converted} 标签的模组生物）达到这个数量
     * 就不再继续转化；{@code <= 0} 表示这一档不转化（见 {@link #conversionEnabled()}）。
     *
     * <p>只数转化产物而不数"附近所有模组生物"：自然刷出来的怪再多也不该把转化关掉，那是刷怪平衡该管的事。</p>
     */
    public int nearbyConversionCap() {
        return this.nearbyConversionCap;
    }

    /** 这一档是否还会发生「击杀模组外生物 → 尸体里长出一只感染生物」。 */
    public boolean conversionEnabled() {
        return this.nearbyConversionCap > 0;
    }

    public float crawlerFusionChance() {
        return this.crawlerFusionChance;
    }

    public int crawlerFusionsToEvolve() {
        return this.crawlerFusionsToEvolve;
    }

    public int gazeExecuteTicks() {
        return this.gazeExecuteTicks;
    }

    public int gazeErosionStartTicks() {
        return this.gazeErosionStartTicks;
    }

    public int gazeErosionStepTicks() {
        return this.gazeErosionStepTicks;
    }

    /**
     * 按 id 或中文名解析一档难度，认不出来时返回 {@code null}（调用方负责报错）。
     *
     * <p>id 大小写不敏感，两边都会 trim —— 命令参数与存档里的字符串都走这里。</p>
     */
    public static SpdDifficulty byId(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        for (SpdDifficulty difficulty : values()) {
            if (difficulty.id.equalsIgnoreCase(value) || difficulty.chineseName.equals(value)) {
                return difficulty;
            }
        }
        return null;
    }
}
