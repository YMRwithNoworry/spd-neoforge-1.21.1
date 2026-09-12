package com.example.spd.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 黯蚀液金块：液金涌泉喷出的高温液态金属。
 *
 * <p>踩上去会受到高温伤害，并在周围持续冒出熔岩粒子与金属蒸汽。</p>
 */
public class DarkErodedLiquidGoldBlock extends Block {

    public static final MapCodec<DarkErodedLiquidGoldBlock> CODEC =
            simpleCodec(DarkErodedLiquidGoldBlock::new);

    public DarkErodedLiquidGoldBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!entity.isSteppingCarefully() && entity instanceof LivingEntity) {
            entity.hurt(level.damageSources().hotFloor(), 2.0F);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        if (random.nextFloat() < 0.45F) {
            level.addParticle(
                    ParticleTypes.LAVA,
                    x + (random.nextDouble() - 0.5) * 0.7,
                    pos.getY() + 1.0,
                    z + (random.nextDouble() - 0.5) * 0.7,
                    0.0,
                    0.08,
                    0.0);
        }
        if (random.nextFloat() < 0.35F) {
            level.addParticle(
                    ParticleTypes.SMOKE,
                    x + (random.nextDouble() - 0.5) * 0.9,
                    pos.getY() + 1.0 + random.nextDouble() * 0.4,
                    z + (random.nextDouble() - 0.5) * 0.9,
                    0.0,
                    0.02,
                    0.0);
        }
    }
}
