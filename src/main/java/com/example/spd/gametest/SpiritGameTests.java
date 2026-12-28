package com.example.spd.gametest;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Spd.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpiritGameTests {
    @GameTest(template = "origin_empty", batch = "spirit_guard", timeoutTicks = 90)
    public static void watchesFollowsAndInterceptsOneHit(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 3, 8), Blocks.STONE);
        helper.setBlock(new BlockPos(10, 3, 8), Blocks.STONE);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(10.5, 4, 8.5)));
        var trackedPlayer = new FakePlayer(helper.getLevel(), player.getGameProfile());
        trackedPlayer.setPos(player.position());
        helper.getLevel().addNewPlayer(trackedPlayer);
        var spirit = helper.spawn(Spd.SPIRIT.get(), new Vec3(4.5, 4, 8.5));
        float health = player.getHealth();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(spirit.isWatching(), "Spirit did not notice the player"))
                .thenExecuteAfter(18, () -> {
                    helper.assertTrue(spirit.distanceToSqr(player) > 25, "Spirit skipped the watch phase");
                    helper.assertTrue(Math.abs(spirit.getEyeY() - player.getEyeY()) < .1, "Wrong hover height");
                })
                .thenWaitUntil(() -> helper.assertTrue(spirit.distanceToSqr(player) < 6, "Spirit did not follow"))
                .thenExecute(() -> {
                    player.hurt(player.damageSources().generic(), 6);
                    helper.assertTrue(player.getHealth() == health, "First hit reached the player");
                })
                .thenExecuteAfter(3, () -> {
                    double remaining = spirit.getBoundingBox().getCenter().distanceTo(player.getBoundingBox().getCenter());
                    helper.assertTrue(spirit.isAlive() && remaining < 1.1, "Dash distance remaining: " + remaining
                            + ", removed: " + spirit.isRemoved() + ", tick: " + spirit.tickCount);
                    player.hurt(player.damageSources().generic(), 6);
                    helper.assertTrue(player.getHealth() == health - 6, "One spirit absorbed two hits");
                })
                .thenExecuteAfter(4, () -> {
                    helper.getLevel().removePlayerImmediately(trackedPlayer, Entity.RemovalReason.DISCARDED);
                    helper.assertTrue(spirit.isRemoved(), "Spirit remained after impact");
                })
                .thenSucceed();
    }
}
