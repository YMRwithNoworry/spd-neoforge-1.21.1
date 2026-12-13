package com.example.spd.block;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class LiquidStorageTankBlock extends Block implements EntityBlock {
    public static final IntegerProperty WATER_LEVEL = IntegerProperty.create("water_level", 0, 3);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final float MODEL_SCALE = 1.03F;

    private static final double MODEL_HALF_FOOTPRINT = 11.92363272 * MODEL_SCALE / 16.0;
    private static final double MODEL_MIN_Y = -0.0544 * MODEL_SCALE / 16.0;
    private static final double MODEL_MAX_Y = 32.8848 * MODEL_SCALE / 16.0;

    public LiquidStorageTankBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WATER_LEVEL, 0).setValue(PART, Part.NORTH_WEST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATER_LEVEL, PART);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(PART) == Part.NORTH_WEST
                ? RenderShape.ENTITYBLOCK_ANIMATED
                : RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Part part = state.getValue(PART);
        double minX = Math.max(0.0, 1.0 - MODEL_HALF_FOOTPRINT - part.x);
        double maxX = Math.min(1.0, 1.0 + MODEL_HALF_FOOTPRINT - part.x);
        double minZ = Math.max(0.0, 1.0 - MODEL_HALF_FOOTPRINT - part.z);
        double maxZ = Math.min(1.0, 1.0 + MODEL_HALF_FOOTPRINT - part.z);
        return Shapes.box(minX, MODEL_MIN_Y, minZ, maxX, MODEL_MAX_Y, maxZ);
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos origin = context.getClickedPos();
        Level level = context.getLevel();
        for (Part part : Part.values()) {
            if (!level.getBlockState(origin.offset(part.x, 0, part.z)).canBeReplaced()) {
                return null;
            }
        }
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(
            Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) {
            return;
        }
        for (Part part : Part.values()) {
            if (part == Part.NORTH_WEST) {
                continue;
            }
            level.setBlock(
                    pos.offset(part.x, 0, part.z),
                    defaultBlockState().setValue(PART, part),
                    Block.UPDATE_ALL);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.NORTH_WEST
                ? new com.example.spd.block.entity.LiquidStorageTankBlockEntity(pos, state)
                : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        BlockPos masterPos = masterPos(pos, state);
        BlockState masterState = level.getBlockState(masterPos);
        int waterLevel = masterState.getValue(WATER_LEVEL);
        if (stack.is(Items.WATER_BUCKET) && waterLevel < 3) {
            if (!level.isClientSide) {
                setWaterLevel(level, masterPos, waterLevel + 1);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(Items.BUCKET) && waterLevel > 0) {
            if (!level.isClientSide) {
                setWaterLevel(level, masterPos, waterLevel - 1);
                player.setItemInHand(
                        hand,
                        ItemUtils.createFilledResult(stack, player, new ItemStack(Items.WATER_BUCKET)));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean movedByPiston) {
        if (!replacement.is(this)) {
            BlockPos masterPos = masterPos(pos, state);
            for (Part part : Part.values()) {
                BlockPos partPos = masterPos.offset(part.x, 0, part.z);
                if (!partPos.equals(pos) && level.getBlockState(partPos).is(this)) {
                    level.setBlock(partPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        super.onRemove(state, level, pos, replacement, movedByPiston);
    }

    private static BlockPos masterPos(BlockPos pos, BlockState state) {
        Part part = state.getValue(PART);
        return pos.offset(-part.x, 0, -part.z);
    }

    private static void setWaterLevel(Level level, BlockPos masterPos, int waterLevel) {
        for (Part part : Part.values()) {
            BlockPos partPos = masterPos.offset(part.x, 0, part.z);
            BlockState partState = level.getBlockState(partPos);
            if (partState.getBlock() instanceof LiquidStorageTankBlock) {
                level.setBlock(partPos, partState.setValue(WATER_LEVEL, waterLevel), Block.UPDATE_ALL);
            }
        }
    }

    public enum Part implements StringRepresentable {
        NORTH_WEST("north_west", 0, 0),
        NORTH_EAST("north_east", 1, 0),
        SOUTH_WEST("south_west", 0, 1),
        SOUTH_EAST("south_east", 1, 1);

        private final String name;
        private final int x;
        private final int z;

        Part(String name, int x, int z) {
            this.name = name;
            this.x = x;
            this.z = z;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
