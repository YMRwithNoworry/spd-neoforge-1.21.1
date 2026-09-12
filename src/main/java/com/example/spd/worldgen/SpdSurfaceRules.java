package com.example.spd.worldgen;

import com.example.spd.Spd;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.SurfaceRules;

/**
 * 模组自定义群系的地表规则。
 *
 * <p>规则只负责各群系需要替换的浅层方块，其余深度不返回任何方块状态，TerraBlender 会自动回退到主世界默认规则，
 * 因此石头、深板岩、基岩、含水层沙子等行为保持原版。</p>
 */
public final class SpdSurfaceRules {

    private static final SurfaceRules.RuleSource HATEFUL_GRASS_BLOCK =
            makeStateRule(Spd.HATEFUL_GRASS_BLOCK.get());
    private static final SurfaceRules.RuleSource GRUDGE_SOIL = makeStateRule(Spd.GRUDGE_SOIL.get());
    private static final SurfaceRules.RuleSource BLIGHTGRIT = makeStateRule(Spd.BLIGHTGRIT.get());

    /** 怨林：水面及以上铺“抱有恨意的草方块”，水下则铺“怨壤”。 */
    private static final SurfaceRules.RuleSource GRUDGE_GROVE_SURFACE = SurfaceRules.sequence(
            SurfaceRules.ifTrue(SurfaceRules.waterBlockCheck(-1, 0), HATEFUL_GRASS_BLOCK),
            GRUDGE_SOIL);

    private SpdSurfaceRules() {
    }

    public static SurfaceRules.RuleSource overworldRules() {
        return SurfaceRules.sequence(grudgeGroveRules(), abyssalGrudgeSeaRules());
    }

    public static SurfaceRules.RuleSource grudgeGroveRules() {
        return SurfaceRules.ifTrue(
                SurfaceRules.isBiome(SpdBiomes.GRUDGE_GROVE),
                SurfaceRules.sequence(
                        SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, GRUDGE_GROVE_SURFACE),
                        SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, GRUDGE_SOIL)));
    }

    /** 怨渊海：海床表层与表层以下都替换成黯蚀黑砂，形成厚重的黑色金属砂层。 */
    public static SurfaceRules.RuleSource abyssalGrudgeSeaRules() {
        return SurfaceRules.ifTrue(
                SurfaceRules.isBiome(SpdBiomes.ABYSSAL_GRUDGE_SEA),
                SurfaceRules.sequence(
                        SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, BLIGHTGRIT),
                        SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, BLIGHTGRIT)));
    }

    private static SurfaceRules.RuleSource makeStateRule(Block block) {
        return SurfaceRules.state(block.defaultBlockState());
    }
}
