package com.example.spd.entity;

import com.example.spd.weather.BloodRainGrowth;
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
 * <p>自然、区块生成与结构生成只允许出现在感染地形：脚下是 {@code spd:infected_terrain} 里的方块，
 * 或者身处任一 SPD 感染群系。感染地形上无视亮度，白天照刷。这样常规主世界不会被 SPD 怪占满，
 * 玩家铺设的感染地仍会吸引它们；血雨疯长与刷怪共用 {@link BloodRainGrowth#isInfectedTerrain} 判定。</p>
 *
 * <p>其余一律照抄原版：难度不能是和平，落点必须是合法地面（{@link Mob#checkMobSpawnRules}）。
 * 「位置本身合不合法」（{@code SpawnPlacements.isSpawnPositionOk}）与碰撞箱检查由
 * {@code NaturalSpawner} 在本类之前完成，所以这里返回 {@code true} 不会让怪卡进方块里。</p>
 *
 * <p>刷怪蛋、刷怪笼、{@code /summon} 等非自动生成仍按原有规则处理。干旱群系专属的霉尸壳
 * 使用 {@link #dryGroundSpawnRules}，继续遵循自己的群系限制。</p>
 */
public final class SpdSpawnRules {

    private SpdSpawnRules() {
    }

    /**
     * 地面怪：地狱 / 末地那样的「不需要亮度」生成方式照旧放行，感染地形上也无视亮度，其余够暗才刷。
     *
     * @param entityType 必须是 {@link Mob} 的子类（{@link Mob#checkMobSpawnRules} 的形参要求）
     */
    public static boolean monsterSpawnRules(
            EntityType<? extends Mob> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return monsterSpawnRules(entityType, level, spawnType, pos, random, true);
    }

    private static boolean monsterSpawnRules(
            EntityType<? extends Mob> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random,
            boolean requireInfectedTerrain) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (!Mob.checkMobSpawnRules(entityType, level, spawnType, pos, random)) {
            return false;
        }
        boolean infectedTerrain = BloodRainGrowth.isInfectedTerrain(level, pos);
        if (requireInfectedTerrain && isAutomaticSpawn(spawnType) && !infectedTerrain) {
            return false;
        }
        if (MobSpawnType.ignoresLightRequirements(spawnType)
                || infectedTerrain) {
            return true;
        }
        return Monster.isDarkEnoughToSpawn(level, pos, random);
    }

    public static boolean isAllowedOnInfectedTerrain(
            ServerLevelAccessor level, MobSpawnType spawnType, BlockPos pos) {
        return !isAutomaticSpawn(spawnType) || BloodRainGrowth.isInfectedTerrain(level, pos);
    }

    private static boolean isAutomaticSpawn(MobSpawnType spawnType) {
        return spawnType == MobSpawnType.NATURAL
                || spawnType == MobSpawnType.CHUNK_GENERATION
                || spawnType == MobSpawnType.STRUCTURE;
    }

    /** 与 {@link #monsterSpawnRules} 一致，但额外要求头顶见天（原版尸壳的身份判据）。 */
    public static boolean dryGroundSpawnRules(
            EntityType<? extends Mob> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return monsterSpawnRules(entityType, level, spawnType, pos, random, false)
                && (MobSpawnType.isSpawner(spawnType) || level.canSeeSky(pos));
    }
}
