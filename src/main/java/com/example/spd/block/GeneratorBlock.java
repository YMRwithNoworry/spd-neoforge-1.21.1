package com.example.spd.block;

import com.example.spd.block.entity.GeneratorBlockEntity;
import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class GeneratorBlock extends Block implements EntityBlock, BlockUIMenuType.BlockUI {
    public static final BooleanProperty ASSEMBLED = BooleanProperty.create("assembled");

    public GeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ASSEMBLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ASSEMBLED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GeneratorBlockEntity(pos, state);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            if (state.getValue(ASSEMBLED)) {
                GeneratorCarry.pickUp(serverPlayer, pos);
            } else {
                BlockUIMenuType.openUI(serverPlayer, pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && !state.getValue(ASSEMBLED)
                && level.getBlockEntity(pos) instanceof GeneratorBlockEntity generator) {
            Containers.dropContents(level, pos, generator.parts);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    public boolean stillValid(BlockUIMenuType.BlockUIHolder holder) {
        var level = holder.player.level();
        return level.getBlockEntity(holder.pos) instanceof GeneratorBlockEntity generator
                && !generator.getBlockState().getValue(ASSEMBLED)
                && holder.player.canInteractWithBlock(holder.pos, 4);
    }

    @Override
    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        if (holder.player.level().getBlockEntity(holder.pos) instanceof GeneratorBlockEntity generator) {
            return generator.createUI(holder.player);
        }
        return new ModularUI(UI.of(new UIElement()), holder.player);
    }
}
