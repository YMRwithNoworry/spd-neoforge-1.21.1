package com.example.spd.block;

import com.example.spd.item.LaboratoryKeycardItem;
import com.example.spd.item.LaboratoryKeycardItem.Grade;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

public final class LaboratoryDoorBlock extends DoorBlock {
    public static final EnumProperty<Grade> CLEARANCE = EnumProperty.create("clearance", Grade.class);

    public LaboratoryDoorBlock() {
        super(BlockSetType.IRON, Properties.ofFullCopy(Blocks.IRON_DOOR).strength(8, 1200));
        registerDefaultState(defaultBlockState().setValue(CLEARANCE, Grade.D));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CLEARANCE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(OPEN, false).setValue(POWERED, false);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   BlockPos fromPos, boolean moving) {
        // Only the keycard can actuate this door.
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
            BlockState door = level.getBlockState(lower);
            if (!door.is(this)) return InteractionResult.FAIL;
            Grade required = door.getValue(CLEARANCE);
            if (player.isHolding(stack -> LaboratoryKeycardItem.grantsAccess(stack, required))) {
                setOpen(player, level, door, lower, true);
                level.scheduleTick(lower, this, 80);
            } else {
                player.displayClientMessage(Component.translatable("message.spd.card_required", required.name()), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(OPEN)) return;
        if (level.getEntitiesOfClass(Player.class, new AABB(pos).expandTowards(0, 1, 0)).isEmpty()) {
            setOpen(null, level, state, pos, false);
        } else {
            level.scheduleTick(pos, this, 10);
        }
    }
}
