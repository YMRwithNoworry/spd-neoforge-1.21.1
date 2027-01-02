package com.example.spd.item;

import com.example.spd.Spd;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class PlantDew {
    private static final TagKey<Block> DEW_PLANTS =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "dew_plants"));

    private PlantDew() {}

    private static boolean isPlant(BlockState state) {
        var block = state.getBlock();
        return block instanceof BushBlock || block instanceof GrowingPlantBlock
                || block instanceof LeavesBlock || block instanceof VineBlock
                || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CROPS) || state.is(BlockTags.LEAVES)
                || (state.is(BlockTags.FLOWER_POTS) && !state.is(Blocks.FLOWER_POT))
                || state.is(DEW_PLANTS);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void collect(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        var level = event.getLevel();
        var pos = event.getPos();
        if (!event.getItemStack().is(Items.GLASS_BOTTLE) || player.isSpectator()
                || event.getUseItem() == TriState.FALSE || !level.mayInteract(player, pos)
                || !isPlant(level.getBlockState(pos))) return;
        if (!level.isClientSide()) {
            player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(
                    event.getItemStack(), player, new ItemStack(Spd.PLANT_DEW.get())));
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1, 1.2F);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
        event.setCanceled(true);
    }
}
