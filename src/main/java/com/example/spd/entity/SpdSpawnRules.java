package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.worldgen.SpdBiomes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * SPD 地面怪共用的自然生成判据。
 *
 * <p>非感染地形沿用原版的黑暗要求，让主世界夜间和黑暗区域能自然生成 SPD 怪。感染地形保留白天生成。</p>
 *
 * <p>其余沿用原版规则：和平难度不生成，落点必须是合法地面（{@link Mob#checkMobSpawnRules}）。
 * 「位置本身合不合法」与碰撞箱检查由 {@code NaturalSpawner} 提前完成。刷怪蛋、刷怪笼和 {@code /summon}
 * 不受自然生成群系表影响。</p>
 */
public final class SpdSpawnRules {

    private SpdSpawnRules() {
    }

    /**
     * 地面怪遵循原版黑暗要求，感染地形允许白天生成。
     *
     * @param entityType 必须是 {@link Mob} 的子类（{@link Mob#checkMobSpawnRules} 的形参要求）
     */
    public static boolean monsterSpawnRules(
            EntityType<? extends Mob> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (!Mob.checkMobSpawnRules(entityType, level, spawnType, pos, random)) {
            return false;
        }
        if (MobSpawnType.ignoresLightRequirements(spawnType)
                || isInfectedTerrain(level, pos)) {
            return true;
        }
        return Monster.isDarkEnoughToSpawn(level, pos, random);
    }

    /** 与 {@link #monsterSpawnRules} 一致，但额外要求头顶见天（原版尸壳的身份判据）。 */
    public static boolean dryGroundSpawnRules(
            EntityType<? extends Mob> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return monsterSpawnRules(entityType, level, spawnType, pos, random)
                && (MobSpawnType.isSpawner(spawnType) || level.canSeeSky(pos));
    }

    private static final TagKey<Block> INFECTED_TERRAIN =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "infected_terrain"));

    public static boolean isInfectedTerrain(LevelReader level, BlockPos pos) {
        if (level.getBlockState(pos.below()).is(INFECTED_TERRAIN)) {
            return true;
        }
        return isInfectedBiome(level, pos);
    }

    public static boolean isInfectedBiome(LevelReader level, BlockPos pos) {
        var biome = level.getBiome(pos);
        return biome.is(SpdBiomes.GRUDGE_GROVE)
                || biome.is(SpdBiomes.ABYSSAL_GRUDGE_SEA)
                || biome.is(SpdBiomes.GRUDGE_CINDER_WASTE)
                || biome.is(SpdBiomes.BLOODMARROW_MIRE)
                || biome.is(SpdBiomes.INVERSE_GRUDGE_RIFT)
                || biome.is(SpdBiomes.CYST_HIGHLANDS);
    }
}
