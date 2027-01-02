package com.example.spd.bunker;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class LiftGateBlock extends Block {
    static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    private static final int STEPS = 32;
    private static final VoxelShape[][] SHAPES = buildShapes();

    public LiftGateBlock(Properties properties) {
        super(properties.noOcclusion().dynamicShape());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(PART) == 4 ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        int part = state.getValue(PART);
        BlockPos panel = pos.offset(1 - part % 3, 1 - part / 3, -4);
        int gap = 0;
        if (world.getBlockEntity(panel) instanceof BunkerControlEntity control && control.gateMotion() != null
                && control.getLevel() != null) {
            float slide = control.gateMotion().slide(control.getLevel().getGameTime(), 0);
            gap = Math.min(STEPS, Math.round(slide * STEPS / 8));
        }
        return SHAPES[part][gap];
    }

    private static VoxelShape[][] buildShapes() {
        VoxelShape[][] shapes = new VoxelShape[9][STEPS + 1];
        for (int part = 0; part < 9; part++) {
            int x = part % 3;
            int y = part / 3;
            VoxelShape frame = Shapes.empty();
            if (x == 0) frame = Shapes.or(Shapes.box(0, 0, 0, .5, 1, 1), Shapes.box(.5, 0, .284, .86, 1, .784));
            if (x == 2) frame = Shapes.or(Shapes.box(.5, 0, 0, 1, 1, 1), Shapes.box(.14, 0, .284, .5, 1, .784));
            if (y == 2) frame = Shapes.or(frame, Shapes.box(0, .56, .284, 1, 1, .784));
            for (int step = 0; step <= STEPS; step++) {
                double halfGap = .64 * step / STEPS;
                double top = y == 2 ? .56 : 1;
                VoxelShape result = frame;
                double left = Math.min(1, 1.5 - x - halfGap);
                double right = Math.max(0, 1.5 - x + halfGap);
                if (left > 0) result = Shapes.or(result, Shapes.box(0, 0, .38, left, top, .62));
                if (right < 1) result = Shapes.or(result, Shapes.box(right, 0, .38, 1, top, .62));
                shapes[part][step] = result;
            }
        }
        return shapes;
    }
}
