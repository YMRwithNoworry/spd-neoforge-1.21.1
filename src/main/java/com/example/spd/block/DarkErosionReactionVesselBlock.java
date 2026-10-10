package com.example.spd.block;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.example.spd.block.entity.DarkErosionReactionVesselBlockEntity;
import com.example.spd.worldgen.SpdBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.Containers;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

public final class DarkErosionReactionVesselBlock extends Block implements EntityBlock {
    public DarkErosionReactionVesselBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DarkErosionReactionVesselBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        if (type != Spd.DARK_EROSION_REACTION_VESSEL_BE.get()) {
            return null;
        }
        return (tickerLevel, tickerPos, tickerState, blockEntity) ->
                DarkErosionReactionVesselBlockEntity.serverTick(
                        tickerLevel,
                        tickerPos,
                        tickerState,
                        (DarkErosionReactionVesselBlockEntity) blockEntity);
    }

    @Override
    public InteractionResult use(
            BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (!(level.getBlockEntity(pos) instanceof DarkErosionReactionVesselBlockEntity vessel)) return InteractionResult.PASS;
            net.minecraftforge.network.NetworkHooks.openScreen(serverPlayer, vessel, pos);
            SpdAdvancements.award(serverPlayer, SpdAdvancements.REACTION_VESSEL_REMAINS);
            if (level.getBiome(pos).is(SpdBiomes.ABYSSAL_GRUDGE_SEA)) {
                SpdAdvancements.award(serverPlayer, SpdAdvancements.SUNKEN_TEMPLE);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock())
                && level.getBlockEntity(pos) instanceof DarkErosionReactionVesselBlockEntity vessel) {
            Containers.dropContents(level, pos, vessel);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

}
