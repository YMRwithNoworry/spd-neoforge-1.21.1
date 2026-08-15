package com.example.spd.block;

import com.mojang.serialization.MapCodec;
import com.example.spd.Spd;
import com.example.spd.effect.GrudgeEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class GrudgeThornsBlock extends BushBlock {
    public static final MapCodec<GrudgeThornsBlock> CODEC = simpleCodec(GrudgeThornsBlock::new);
    private static final int DAMAGE_INTERVAL_TICKS = 20;
    private static final int SLOWNESS_DURATION_TICKS = 5 * 20;
    private static final float DAMAGE_AMOUNT = 1.0F;
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 2.0, 15.0, 5.0, 14.0);

    public GrudgeThornsBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (!level.isClientSide
                && entity instanceof LivingEntity livingEntity
                && livingEntity.tickCount % DAMAGE_INTERVAL_TICKS == 0) {
            if (livingEntity.hurt(level.damageSources().sweetBerryBush(), DAMAGE_AMOUNT)) {
                livingEntity.addEffect(new MobEffectInstance(Spd.GRUDGE, GrudgeEffect.DURATION_TICKS));
            }
            livingEntity.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SLOWDOWN,
                    SLOWNESS_DURATION_TICKS,
                    1));
        }
    }
}
