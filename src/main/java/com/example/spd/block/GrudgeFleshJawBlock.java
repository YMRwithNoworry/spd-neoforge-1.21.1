package com.example.spd.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public final class GrudgeFleshJawBlock extends Block {
    private static final int DAMAGE_INTERVAL_TICKS = 100;
    private static final float DAMAGE_AMOUNT = 5.0F;

    public GrudgeFleshJawBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (!level.isClientSide
                && entity instanceof LivingEntity livingEntity
                && livingEntity.tickCount % DAMAGE_INTERVAL_TICKS == 0) {
            livingEntity.hurt(level.damageSources().magic(), DAMAGE_AMOUNT);
        }
    }
}
