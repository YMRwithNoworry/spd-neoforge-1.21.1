package com.example.spd.worldgen;

import com.example.spd.Spd;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.VerticalAnchor;

/**
 * 模组自定义群系的地表规则。
 *
 * <p>规则只负责各群系需要替换的方块，其余深度不返回任何方块状态，TerraBlender 会自动回退到主世界默认规则。</p>
 *
 * <p>五座感染群系（怨林、怨渊海、怨烬荒原、血髓沼泽、逆相裂谷）都替换感染地形中的石柱：石头 → 怨蚀岩，深板岩 → 怨渊板岩。
 * 深板岩分层沿用与原版 {@code minecraft:overworld} 完全相同的 {@code minecraft:deepslate} 随机梯度
 * （Y ≤ 0 恒为真、Y ≥ 8 恒为假，中间随机过渡），因此替换边界与原版深板岩逐块一致。</p>
 *
 * <p>原版 {@code minecraft:bedrock_floor} 曲线命中时本类不返回任何方块状态，基岩层仍然由原版规则生成，
 * 不会被怨蚀岩顶掉。</p>
 *
 * <p>注意：地表规则只会作用于噪声默认方块（主世界即石头），水、空气、泥土等方块不受影响。</p>
 */
public final class SpdSurfaceRules {

    private static final SurfaceRules.RuleSource HATEFUL_GRASS_BLOCK =
            makeStateRule(Spd.HATEFUL_GRASS_BLOCK.get());
    private static final SurfaceRules.RuleSource GRUDGE_SOIL = makeStateRule(Spd.GRUDGE_SOIL.get());
    private static final SurfaceRules.RuleSource BLIGHTGRIT = makeStateRule(Spd.BLIGHTGRIT.get());
    private static final SurfaceRules.RuleSource GRUDGE_ERODED_ROCK =
            makeStateRule(Spd.GRUDGE_ERODED_ROCK.get());
    private static final SurfaceRules.RuleSource GRUDGE_ABYSSAL_DEEPSLATE =
            makeStateRule(Spd.GRUDGE_ABYSSAL_DEEPSLATE.get());
    private static final SurfaceRules.RuleSource SALT_CRYSTAL = makeStateRule(Spd.SALT_CRYSTAL_BLOCK.get());

    /** 与原版同名同参数，因此与原版深板岩的分层边界完全一致。 */
    private static final SurfaceRules.ConditionSource DEEPSLATE_LAYER = SurfaceRules.verticalGradient(
            "minecraft:deepslate", VerticalAnchor.absolute(0), VerticalAnchor.absolute(8));

    /** 与原版同名同参数；命中时本模组规则返回 null，把基岩层交还给原版规则。 */
    private static final SurfaceRules.ConditionSource BEDROCK_FLOOR = SurfaceRules.verticalGradient(
            "minecraft:bedrock_floor", VerticalAnchor.aboveBottom(0), VerticalAnchor.aboveBottom(5));

    /** 深板岩层放怨渊板岩，其余石头放怨蚀岩。 */
    private static final SurfaceRules.RuleSource INFECTED_STONE = SurfaceRules.ifTrue(
            SurfaceRules.not(BEDROCK_FLOOR),
            SurfaceRules.sequence(
                    SurfaceRules.ifTrue(DEEPSLATE_LAYER, GRUDGE_ABYSSAL_DEEPSLATE),
                    GRUDGE_ERODED_ROCK));

    /** 怨林：水面及以上铺“抱有恨意的草方块”，水下则铺“怨壤”。 */
    private static final SurfaceRules.RuleSource GRUDGE_GROVE_SURFACE = SurfaceRules.sequence(
            SurfaceRules.ifTrue(SurfaceRules.waterBlockCheck(-1, 0), HATEFUL_GRASS_BLOCK),
            GRUDGE_SOIL);

    /** 怨烬荒原：裸露的怨蚀岩覆盖焦化高地，表层夹一层怨壤。 */
    private static final SurfaceRules.RuleSource CINDER_WASTE_SURFACE = SurfaceRules.sequence(
            SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, GRUDGE_ERODED_ROCK),
            SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, GRUDGE_SOIL),
            INFECTED_STONE);

    /** 血髓沼泽：低地覆以怨壤，水下则形成黯蚀黑砂的感染泥床。 */
    private static final SurfaceRules.RuleSource BLOODMARROW_MIRE_SURFACE = SurfaceRules.sequence(
            SurfaceRules.ifTrue(
                    SurfaceRules.ON_FLOOR,
                    SurfaceRules.sequence(
                            SurfaceRules.ifTrue(SurfaceRules.waterBlockCheck(-1, 0), GRUDGE_SOIL),
                            BLIGHTGRIT)),
            SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, GRUDGE_SOIL),
            INFECTED_STONE);

    /** 逆相裂谷：高耸裸岩与怨渊板岩层构成破碎裂壁。 */
    private static final SurfaceRules.RuleSource INVERSE_GRUDGE_RIFT_SURFACE = SurfaceRules.sequence(
            SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, GRUDGE_ERODED_ROCK),
            SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, GRUDGE_ABYSSAL_DEEPSLATE),
            INFECTED_STONE);

    private SpdSurfaceRules() {
    }

    public static SurfaceRules.RuleSource overworldRules() {
        return SurfaceRules.sequence(
                grudgeGroveRules(),
                abyssalGrudgeSeaRules(),
                grudgeCinderWasteRules(),
                bloodmarrowMireRules(),
                inverseGrudgeRiftRules(),
                SurfaceRules.ifTrue(SurfaceRules.isBiome(SpdBiomes.CYST_HIGHLANDS),
                        SurfaceRules.ifTrue(SurfaceRules.not(BEDROCK_FLOOR), makeStateRule(Spd.CYST.get()))),
                saltCrystalLandRules());
    }

    public static SurfaceRules.RuleSource grudgeGroveRules() {
        return SurfaceRules.ifTrue(
                SurfaceRules.isBiome(SpdBiomes.GRUDGE_GROVE),
                SurfaceRules.sequence(
                        SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, GRUDGE_GROVE_SURFACE),
                        SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, GRUDGE_SOIL),
                        INFECTED_STONE));
    }

    /** 怨渊海：海床表层与表层以下都替换成黯蚀黑砂，形成厚重的黑色金属砂层。 */
    public static SurfaceRules.RuleSource abyssalGrudgeSeaRules() {
        return SurfaceRules.ifTrue(
                SurfaceRules.isBiome(SpdBiomes.ABYSSAL_GRUDGE_SEA),
                SurfaceRules.sequence(
                        SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, BLIGHTGRIT),
                        SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, BLIGHTGRIT),
                        INFECTED_STONE));
    }

    /** 怨烬荒原：焦化高地裸露怨蚀岩，地表以下覆以怨壤。 */
    public static SurfaceRules.RuleSource grudgeCinderWasteRules() {
        return SurfaceRules.ifTrue(
                SurfaceRules.isBiome(SpdBiomes.GRUDGE_CINDER_WASTE),
                CINDER_WASTE_SURFACE);
    }

    /** 血髓沼泽：水下地表铺黯蚀黑砂，湿地陆地保留怨壤。 */
    public static SurfaceRules.RuleSource bloodmarrowMireRules() {
        return SurfaceRules.ifTrue(
                SurfaceRules.isBiome(SpdBiomes.BLOODMARROW_MIRE),
                BLOODMARROW_MIRE_SURFACE);
    }

    /** 逆相裂谷：露出怨蚀岩，裂壁深层转为怨渊板岩。 */
    public static SurfaceRules.RuleSource inverseGrudgeRiftRules() {
        return SurfaceRules.ifTrue(
                SurfaceRules.isBiome(SpdBiomes.INVERSE_GRUDGE_RIFT),
                INVERSE_GRUDGE_RIFT_SURFACE);
    }

    /** 盐晶之地以盐晶块覆盖地表与紧邻的表层下方。 */
    public static SurfaceRules.RuleSource saltCrystalLandRules() {
        return SurfaceRules.ifTrue(
                SurfaceRules.isBiome(SpdBiomes.SALT_CRYSTAL_LAND),
                SurfaceRules.sequence(
                        SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, SALT_CRYSTAL),
                        SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, SALT_CRYSTAL)));
    }

    private static SurfaceRules.RuleSource makeStateRule(Block block) {
        return SurfaceRules.state(block.defaultBlockState());
    }
}
