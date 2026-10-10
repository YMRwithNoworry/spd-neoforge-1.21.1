package com.example.spd.gametest;

import com.example.spd.Spd;
import com.example.spd.entity.DreamInterferenceEvents;
import com.example.spd.entity.ai.DreamerCombat;
import com.example.spd.entity.ai.InfectedReinforcements;
import com.example.spd.network.DreamInterferencePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Spd.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DreamerCombatGameTests {
    private static BlockPos arena(GameTestHelper helper, int height) {
        BlockPos anchor = helper.absolutePos(BlockPos.ZERO);
        BlockPos base = new BlockPos(anchor.getX() + 1, height, anchor.getZ() + 1);
        for (var entity : helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                new net.minecraft.world.phys.AABB(base).inflate(48, 12, 48))) entity.discard();
        for (int x = -12; x <= 32; x++) {
            for (int z = -12; z <= 12; z++) {
                helper.getLevel().setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                // 测试世界会保存；重复运行时清掉前次测试地形，且不随高度图不断抬高。
                for (int y = 0; y <= 4; y++) helper.getLevel().setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
        return base;
    }
    private static Player player(GameTestHelper helper, BlockPos pos) {
        var player = new net.minecraftforge.common.util.FakePlayer(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "dream-ai-test")) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) { return false; }
            @Override public net.minecraft.server.MinecraftServer getServer() { return level().getServer(); }
        };
        player.getAbilities().instabuild = false;
        player.getAbilities().invulnerable = false;
        // FakePlayer 不推进 ServerPlayer 的出生保护计时；只在测试替身中清零。
        try {
            var protection = net.minecraft.server.level.ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            protection.setAccessible(true);
            protection.setInt(player, 0);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot initialize test player's spawn protection", exception);
        }
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setYRot(0);
        helper.getLevel().addNewPlayer(player);
        return player;
    }

    @GameTest(template = "migration_empty", batch = "dreamer")
    public static void attacksPlayersAndNoLongerHasOldImmunities(GameTestHelper helper) {
        var dreamer = Spd.GRIEVEWRAITH.get().create(helper.getLevel());
        var cow = EntityType.COW.create(helper.getLevel());
        cow.setNoAi(true);
        var player = helper.makeMockSurvivalPlayer();
        dreamer.setTarget(cow);
        helper.assertTrue(dreamer.getTarget() == null, "Dreamer must reject animal targets");
        helper.assertFalse(dreamer.doHurtTarget(cow), "Dreamer must never attack an animal");
        dreamer.setTarget(player);
        helper.assertTrue(dreamer.getTarget() == player, "Dreamer must accept a survival player without gaze or hatred");
        helper.assertTrue(dreamer.canBeAffected(new net.minecraft.world.effect.MobEffectInstance(Spd.BLEED.get(), 40)),
                "Old bleed immunity must be removed");
        helper.succeed();
    }

    @GameTest(template = "migration_empty", batch = "dreamer")
    public static void teleportsBehindAndDodgesEverySuccessfulPlayerHit(GameTestHelper helper) {
        var base = arena(helper, 40);
        Player player = player(helper, base);
        var dreamer = Spd.GRIEVEWRAITH.get().create(helper.getLevel());
        dreamer.setPos(base.getX() + 8.5, base.getY(), base.getZ() + 0.5);
        helper.getLevel().addFreshEntity(dreamer);
        helper.runAtTickTime(2, () -> {
            dreamer.setPos(base.getX() + 8.5, base.getY(), base.getZ() + 0.5);
            helper.assertTrue(dreamer.tryBackstab(player), "A safe backstab must teleport successfully");
            Vec3 offset = dreamer.position().subtract(player.position());
            helper.assertTrue(offset.dot(Vec3.directionFromRotation(0, player.getYRot())) < 0,
                    "Backstab destination must actually be behind the player's facing");
            float before = dreamer.getHealth();
            int dodges = dreamer.evadeCount();
            helper.assertTrue(dreamer.hurt(helper.getLevel().damageSources().playerAttack(player), 2), "Player hit must register");
            helper.assertTrue(dreamer.getHealth() < before, "Dodge must follow damage, not cancel the player's landed hit");
            helper.assertTrue(dreamer.evadeCount() > dodges, "Every successful player hit must immediately attempt evasion");
        });
        helper.runAtTickTime(24, () -> {
            int dodges = dreamer.evadeCount();
            helper.assertTrue(dreamer.hurt(helper.getLevel().damageSources().playerAttack(player), 2), "Second player hit must register");
            helper.assertTrue(dreamer.evadeCount() > dodges, "Second landed hit must evade again, without a long evade cooldown");
            dreamer.discard();
            player.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "migration_empty", batch = "dreamer", timeoutTicks = 100)
    public static void continuouslyPursuesAndBackstabsAPlayer(GameTestHelper helper) {
        var base = arena(helper, 90);
        Player player = player(helper, base);
        var dreamer = Spd.GRIEVEWRAITH.get().create(helper.getLevel());
        dreamer.setPos(base.getX() + 10.5, base.getY(), base.getZ() + 0.5);
        helper.getLevel().addFreshEntity(dreamer);
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(dreamer.getTarget() == player, "Dreamer must acquire a player without provocation");
            helper.assertTrue(dreamer.backstabCount() >= 3, "Dreamer must repeatedly attempt backstabs instead of entering old lock or retreat states");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "Repeated backstabs must really damage the player");
            helper.assertTrue(player.getPersistentData().getInt("SpdDreamStrikes") >= 1,
                    "Successful damage must invoke the interference listener and send its packet");
            helper.assertFalse(player.hasEffect(Spd.GRUDGE_GAZE.get()) || player.hasEffect(Spd.MIND_EROSION.get())
                    || player.hasEffect(Spd.BLEED.get()), "Old gaze, execution and bleed mechanisms must not be applied");
            dreamer.discard();
            player.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "migration_empty", batch = "dreamer")
    public static void movesExistingInfectedAlliesWithoutDuplicatingOrMovingForeignMobs(GameTestHelper helper) {
        var base = arena(helper, 140);
        Player player = player(helper, base);
        var dreamer = Spd.GRIEVEWRAITH.get().create(helper.getLevel());
        dreamer.setPos(base.getX() + 2.5, base.getY(), base.getZ() + 0.5);
        helper.getLevel().addFreshEntity(dreamer);
        var infected = new java.util.ArrayList<Mob>();
        for (int index = 0; index < 4; index++) {
            var mob = Spd.MOLD_ZOMBIE.get().create(helper.getLevel());
            mob.setPos(base.getX() + 22.5 + index, base.getY(), base.getZ() + 0.5);
            helper.getLevel().addFreshEntity(mob);
            infected.add(mob);
        }
        var cow = EntityType.COW.create(helper.getLevel());
        cow.setPos(base.getX() + 20.5, base.getY(), base.getZ() + 1.5);
        cow.setNoAi(true);
        helper.getLevel().addFreshEntity(cow);
        Vec3 cowPosition = cow.position();
        helper.runAtTickTime(2, () -> {
        int moved = InfectedReinforcements.recruit(helper.getLevel(), dreamer, player);
        helper.assertTrue(moved >= 1 && moved <= 3, "Recruitment must move one to three existing infected mobs");
        helper.assertTrue(infected.stream().filter(mob -> InfectedReinforcements.isAssignedTo(mob, player)).count() == moved,
                "Recruited allies must be the original entities assigned to this player");
        helper.assertTrue(infected.stream().filter(mob -> mob.distanceToSqr(player) < 12 * 12).count() == moved,
                "Recruited infected mobs must arrive near the player");
        helper.assertTrue(cow.position().equals(cowPosition), "Foreign mobs must not be transported");
        helper.assertTrue(InfectedReinforcements.recruit(helper.getLevel(), dreamer, player) == 0,
                "Same-player recruitment cooldown must prevent a summon storm");
        for (Mob mob : infected) mob.discard();
        cow.discard();
        dreamer.discard();
        player.discard();
        helper.succeed();
        });
    }

    @GameTest(template = "migration_empty", batch = "dreamer")
    public static void interferenceAccumulatesCapsAndFades(GameTestHelper helper) {
        CompoundTag state = new CompoundTag();
        helper.assertTrue(DreamInterferenceEvents.recordHit(state, 1000) == 1, "First hit must begin the blood-red interference");
        helper.assertTrue(DreamInterferenceEvents.recordHit(state, 1010) == 2, "Second hit must strengthen interference");
        for (int count = 0; count < 20; count++) DreamInterferenceEvents.recordHit(state, 1020);
        helper.assertTrue(DreamInterferenceEvents.recordHit(state, 1030) == 8, "Intensity must be capped");
        helper.assertTrue(DreamInterferenceEvents.recordHit(state, 1600) == 1, "Interference must recover after disengagement");
        var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            DreamInterferencePayload.encode(new DreamInterferencePayload(5), buffer);
            helper.assertTrue(DreamInterferencePayload.decode(buffer).strikes() == 5, "Strike count must survive network encoding");
        } finally { buffer.release(); }
        helper.succeed();
    }

    @GameTest(template = "migration_empty", batch = "dreamer")
    public static void teleportSafetyRejectsUnloadedChunksAndWalls(GameTestHelper helper) {
        var base = arena(helper, 180);
        var dreamer = Spd.GRIEVEWRAITH.get().create(helper.getLevel());
        dreamer.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        helper.assertFalse(DreamerCombat.isSafe(dreamer, helper.getLevel(), new Vec3(20_000_000, base.getY(), 20_000_000)),
                "Teleport must not load faraway chunks");
        helper.getLevel().setBlockAndUpdate(base.above(), Blocks.STONE.defaultBlockState());
        helper.assertFalse(DreamerCombat.isSafe(dreamer, helper.getLevel(), dreamer.position()),
                "Teleport must reject a wall intersecting the full entity body");
        helper.succeed();
    }
}
