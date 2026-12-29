package com.example.spd.gametest;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Spd.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LaboratoryGameTests {
    @GameTest(template = "laboratory/tile_2_2", timeoutTicks = 110)
    public static void securityDoorRequiresCard(GameTestHelper helper) {
        BlockPos door = new BlockPos(8, 5, 12);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertBlockPresent(Spd.LAB_DOOR.get(), door);
        helper.useBlock(door, player);
        helper.assertFalse(helper.getBlockState(door).getValue(DoorBlock.OPEN), "Empty hand opened door");
        helper.setBlock(door.east(), Blocks.REDSTONE_BLOCK);
        helper.assertFalse(helper.getBlockState(door).getValue(DoorBlock.OPEN), "Redstone opened door");
        player.setItemInHand(InteractionHand.MAIN_HAND, Spd.LAB_KEYCARD.get().getDefaultInstance());
        helper.useBlock(door.above(), player);
        helper.assertTrue(helper.getBlockState(door).getValue(DoorBlock.OPEN), "Card failed to open door");
        helper.runAfterDelay(85, () -> {
            helper.assertFalse(helper.getBlockState(door.above()).getValue(DoorBlock.OPEN), "Door stayed open");
            helper.succeed();
        });
    }
}
