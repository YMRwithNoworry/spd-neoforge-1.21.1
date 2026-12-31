package com.example.spd.gametest;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Spd.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OriginGameTests {
    @GameTest(template = "origin_empty", batch = "origin_mob", timeoutTicks = 150)
    public static void divesBeforeHookingAndHurtsMobOncePerSecond(GameTestHelper helper) {
        var cow = helper.spawn(EntityType.COW, new Vec3(8.5, 4, 8.5));
        cow.setNoAi(true);
        cow.setNoGravity(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(50.0D);
        cow.setHealth(50.0F);
        var origin = helper.spawn(Spd.ORIGIN.get(), new Vec3(4.5, 15, 8.5));
        origin.getRandom().setSeed(13);
        helper.assertTrue(origin.getAttributeBaseValue(Attributes.MAX_HEALTH) == 20.0D
                && origin.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) == 5.0D, "Wrong base attributes");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(origin.isLashing(), "Did not dive and start the tail lash"))
                .thenExecute(() -> {
                    helper.assertFalse(cow.isPassenger(), "Hook connected before the lash contact frame");
                    helper.assertTrue(cow.getHealth() == 50.0F, "Origin dealt contact damage before the hook landed");
                })
                .thenWaitUntil(() -> helper.assertTrue(cow.getVehicle() == origin, "Tail lash did not catch the cow"))
                .thenExecuteAfter(18, () -> helper.assertTrue(cow.getHealth() == 45.0F, "Hook did not deal 5 damage"))
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(cow.getHealth() == 39.0F, "Unarmored mob did not take exactly 6 damage");
                    double drop = origin.getY() - cow.getY();
                    helper.assertTrue(drop >= 2.0D && drop <= 3.0D, "Victim must hang 2–3 blocks below Origin");
                    helper.assertTrue(origin.tailOffset().horizontalDistanceSqr() > 0.001D,
                            "Victim did not trail the moving tail");
                })
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(cow.getHealth() == 33.0F, "Ongoing hook damage was not six per second");
                    origin.hurt(origin.damageSources().genericKill(), 100.0F);
                    helper.assertFalse(cow.isPassenger(), "Killing Origin did not release its hooked mob");
                })
                .thenSucceed();
    }

    @GameTest(template = "origin_empty", batch = "origin_player", timeoutTicks = 60)
    public static void playerCannotSneakOutButCanKillTheCarrier(GameTestHelper helper) {
        var origin = helper.spawn(Spd.ORIGIN.get(), new Vec3(8.5, 12, 8.5));
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(origin.position().add(0, -2.5, 0));
        helper.assertTrue(player.startRiding(origin, true), "Could not set up a hooked player");
        helper.assertTrue(origin.getPickRadius() >= 1.25F,
                "Hooked player could not target Origin's body to attack");
        helper.runAtTickTime(10, () -> player.setShiftKeyDown(true));
        helper.runAtTickTime(18, () -> helper.assertTrue(player.getHealth() == 20.0F, "First damage tick was early"));
        helper.runAtTickTime(22, () -> {
            helper.assertTrue(player.getVehicle() == origin, "Sneaking broke the hook");
            helper.assertTrue(player.getHealth() == 17.0F, "Unarmored player did not take exactly 3 damage");
            Vec3 hanging = player.position();
            origin.hurt(origin.damageSources().playerAttack(player), 100.0F);
            helper.assertFalse(player.isPassenger(), "Killing Origin did not immediately free the player");
            helper.assertTrue(player.position().distanceToSqr(hanging) < 0.01D, "Dismount jumped to the carrier's back");
            helper.succeed();
        });
    }

    @GameTest(template = "origin_empty", batch = "origin_spawn", skyAccess = true)
    public static void skySpawnsUseNightOnVanillaTerrainAndDayOnInfectedTerrain(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos ground = helper.absolutePos(new BlockPos(8, 4, 8));
        BlockPos surface = ground.above();
        level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
        setBiome(helper, ground, "minecraft:plains");
        var type = Spd.ORIGIN.get();
        var monsters = level.getBiome(surface).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
        for (var expected : java.util.List.of(type, Spd.BRANCH.get(), Spd.MOLD_HUSK.get(), Spd.GRIEVEWRAITH.get())) {
            helper.assertTrue(monsters.stream().anyMatch(entry -> entry.type == expected),
                    "Missing plains spawn entry for " + expected);
        }
        long time = level.getDayTime();
        try {
            helper.setDayTime(6000);
            level.updateSkyBrightness();
            helper.assertFalse(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, surface, level.random),
                    "Origin spawned on plains during the day");
            helper.setDayTime(18000);
            level.updateSkyBrightness();
            helper.assertTrue(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, surface, level.random),
                    "Origin cannot spawn on plains at night");
            helper.assertFalse(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, ground, level.random),
                    "Underground plains candidate was lifted");
        } finally {
            level.setDayTime(time);
            level.updateSkyBrightness();
        }
        setBiome(helper, ground, "spd:grudge_grove");
        helper.assertTrue(level.getBiome(surface).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream()
                .anyMatch(entry -> entry.type == type), "No natural spawn entry in the infected biome");
        helper.assertFalse(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, surface.below(33), level.random),
                "Natural spawn was allowed below the sampled surface band");
        BlockPos lowerCandidate = surface.below(2);
        helper.assertTrue(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, lowerCandidate, level.random),
                "Natural spawn's sampled subsurface band was rejected");
        helper.assertTrue(SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, surface, level.random),
                "Natural candidate at the infected biome's surface was rejected");
        var origin = type.create(level);
        origin.moveTo(Vec3.atBottomCenterOf(lowerCandidate));
        helper.assertTrue(origin.checkSpawnRules(level, MobSpawnType.NATURAL) && origin.getY() == surface.getY() + 12,
                "Sampled natural spawn was not moved above the local surface");
        setBiome(helper, ground, "minecraft:plains");
        helper.succeed();
    }

    private static void setBiome(GameTestHelper helper, BlockPos center, String biome) {
        var server = helper.getLevel().getServer();
        String command = "fillbiome %d %d %d %d %d %d %s".formatted(center.getX() - 3, center.getY() - 3,
                center.getZ() - 3, center.getX() + 3, center.getY() + 17, center.getZ() + 3, biome);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}
