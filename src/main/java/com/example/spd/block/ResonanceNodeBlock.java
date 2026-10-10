package com.example.spd.block;

import com.example.spd.infection.InfectionEvidence;
import com.example.spd.infection.WorldInfectionData;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionResult;

/** Capped, player-interactive source for regional infection pressure. */
public final class ResonanceNodeBlock extends Block {
    public static final MapCodec<ResonanceNodeBlock> CODEC = simpleCodec(ResonanceNodeBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final int PULSE_TICKS = 1200;

    public ResonanceNodeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, true));
    }

    @Override protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !oldState.is(this) && level instanceof ServerLevel server) {
            WorldInfectionData.get(server).nodePlaced(server, pos);
            server.scheduleTick(pos, this, PULSE_TICKS);
        }
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean movedByPiston) {
        if (!level.isClientSide && !replacement.is(this) && state.getValue(ACTIVE)
                && level instanceof ServerLevel server) {
            WorldInfectionData.get(server).nodeRemoved(server, pos, true);
        }
        super.onRemove(state, level, pos, replacement, movedByPiston);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE)) return;
        WorldInfectionData data = WorldInfectionData.get(level);
        int pressure = data.changePressure(level, pos, 1);
        if (pressure >= 70 && data.nearbyNodeCount(level, pos, 2) >= 2) {
            data.record(level, pos, InfectionEvidence.MIGRATION_TRACED);
            data.record(level, pos, InfectionEvidence.NODE_LINKED);
        }
        if (data.activeNodeCount() >= 3) data.record(level, pos, InfectionEvidence.THREE_ANCHORS);
        level.sendParticles(ParticleTypes.DUST_PLUME, pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D,
                3, 0.25D, 0.2D, 0.25D, 0.01D);
        level.scheduleTick(pos, this, PULSE_TICKS);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (level.isClientSide || !(level instanceof ServerLevel server) || !player.isCrouching()) {
            return InteractionResult.PASS;
        }
        boolean active = state.getValue(ACTIVE);
        if (active) {
            WorldInfectionData.get(server).nodeRemoved(server, pos, true);
            level.setBlock(pos, state.setValue(ACTIVE, false), 3);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("共鸣节点已封控"), true);
        } else {
            WorldInfectionData.get(server).nodePlaced(server, pos);
            level.setBlock(pos, state.setValue(ACTIVE, true), 3);
            server.scheduleTick(pos, this, PULSE_TICKS);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("共鸣节点重新激活"), true);
        }
        return InteractionResult.SUCCESS;
    }
}
