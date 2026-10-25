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
 * <p>与原版 {@link Monster#checkMonsterSpawnRules} 只差<b>亮度那一条</b>：站在感染地形上
 * （脚下是 {@code spd:infected_terrain} 里的方块，或者身处任一 SPD 感染群系）就无视亮度，白天照刷。
 * 这样「感染在扩散」与「怪越来越多」接成同一条链 —— 玩家自己铺的感染地同样会招来怪物，
 * 而且用的是 {@link BloodRainGrowth#isInfectedTerrain} 这一条判定，血雨疯长与刷怪对
 * 「什么算感染地形」的理解永远不会走样。</p>
 *
 * <p>其余一律照抄原版：难度不能是和平，落点必须是合法地面（{@link Mob#checkMobSpawnRules}）。
 * 「位置本身合不合法」（{@code SpawnPlacements.isSpawnPositionOk}）与碰撞箱检查由
 * {@code NaturalSpawner} 在本类之前完成，所以这里返回 {@code true} 不会让怪卡进方块里。</p>
 *
 * <p><b>只影响自然生成</b>：刷怪蛋、刷怪笼、{@code /summon}、结构刷怪都走 spawnType 分支，
 * 不会因为这条判据变得更密。</p>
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
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (!Mob.checkMobSpawnRules(entityType, level, spawnType, pos, random)) {
            return false;
        }
        if (MobSpawnType.ignoresLightRequirements(spawnType)
                || BloodRainGrowth.isInfectedTerrain(level, pos)) {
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
}
