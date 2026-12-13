package com.example.spd.block;

import com.example.spd.Spd;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class LiquidPipeBlock extends Block implements EntityBlock {
    public static final IntegerProperty WATER_LEVEL = IntegerProperty.create("water_level", 0, 3);
    public static final EnumProperty<Connection> CONNECTIONS = EnumProperty.create("connections", Connection.class);

    public LiquidPipeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(WATER_LEVEL, 0)
                .setValue(CONNECTIONS, Connection.WEST_EAST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATER_LEVEL, CONNECTIONS);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
            BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        return defaultBlockState().setValue(CONNECTIONS, findConnections(context.getLevel(), pos));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        refreshConnectedPipes(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BlockState updated = super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        return updated.setValue(CONNECTIONS, findConnections(level, pos));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new com.example.spd.block.entity.LiquidPipeBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        int waterLevel = state.getValue(WATER_LEVEL);
        if (stack.is(Items.WATER_BUCKET) && waterLevel < 3) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(WATER_LEVEL, waterLevel + 1), Block.UPDATE_ALL);
                player.setItemInHand(hand,
                        ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(Items.BUCKET) && waterLevel > 0) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(WATER_LEVEL, waterLevel - 1), Block.UPDATE_ALL);
                player.setItemInHand(hand,
                        ItemUtils.createFilledResult(stack, player, new ItemStack(Items.WATER_BUCKET)));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement,
            boolean movedByPiston) {
        if (!replacement.is(this)) {
            refreshConnectedPipes(level, pos);
        }
        super.onRemove(state, level, pos, replacement, movedByPiston);
    }

    private void refreshConnectedPipes(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = pos.relative(direction);
            BlockState neighbor = level.getBlockState(neighborPos);
            if (neighbor.is(this)) {
                level.setBlock(neighborPos,
                        neighbor.setValue(CONNECTIONS, findConnections(level, neighborPos)), Block.UPDATE_ALL);
            }
        }
    }

    private Connection findConnections(LevelAccessor level, BlockPos pos) {
        List<Direction> connected = new ArrayList<>(6);
        for (Direction direction : Direction.values()) {
            if (level.getBlockState(pos.relative(direction)).is(this)) {
                connected.add(direction);
            }
        }
        if (connected.size() == 0) {
            return Connection.WEST_EAST;
        }
        if (connected.size() == 1) {
            Direction onlyConnection = connected.get(0);
            return Connection.of(onlyConnection, onlyConnection.getOpposite());
        }
        return Connection.of(connected.get(0), connected.get(1));
    }

    public enum Connection implements StringRepresentable {
        DOWN_UP(Direction.DOWN, Direction.UP),
        NORTH_SOUTH(Direction.NORTH, Direction.SOUTH),
        WEST_EAST(Direction.WEST, Direction.EAST),
        DOWN_NORTH(Direction.DOWN, Direction.NORTH),
        DOWN_SOUTH(Direction.DOWN, Direction.SOUTH),
        DOWN_WEST(Direction.DOWN, Direction.WEST),
        DOWN_EAST(Direction.DOWN, Direction.EAST),
        UP_NORTH(Direction.UP, Direction.NORTH),
        UP_SOUTH(Direction.UP, Direction.SOUTH),
        UP_WEST(Direction.UP, Direction.WEST),
        UP_EAST(Direction.UP, Direction.EAST),
        NORTH_WEST(Direction.NORTH, Direction.WEST),
        NORTH_EAST(Direction.NORTH, Direction.EAST),
        SOUTH_WEST(Direction.SOUTH, Direction.WEST),
        SOUTH_EAST(Direction.SOUTH, Direction.EAST);

        private final Direction first;
        private final Direction second;

        Connection(Direction first, Direction second) {
            this.first = first;
            this.second = second;
        }

        public Direction first() {
            return first;
        }

        public Direction second() {
            return second;
        }

        public boolean isElbow() {
            return first.getAxis() != second.getAxis();
        }

        public static Connection of(Direction first, Direction second) {
            for (Connection connection : values()) {
                if ((connection.first == first && connection.second == second)
                        || (connection.first == second && connection.second == first)) {
                    return connection;
                }
            }
            return WEST_EAST;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
