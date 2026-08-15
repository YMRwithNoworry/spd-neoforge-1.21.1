package com.example.spd.entity;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class MoldZombieEntity extends Zombie implements GeoEntity {
    private static final TagKey<Block> INFECTIOUS_BLOCKS = BlockTags.create(
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "infectious_blocks"));
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("mold_zombie.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("mold_zombie.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("mold_zombie.run");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public MoldZombieEntity(EntityType<? extends Zombie> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes();
    }

    public static boolean checkSpawnRules(
            EntityType<MoldZombieEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return level.getBlockState(pos.below()).is(INFECTIOUS_BLOCKS)
                && Monster.checkMonsterSpawnRules(entityType, level, spawnType, pos, random);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            if (!state.isMoving()) {
                state.setAndContinue(IDLE);
                return PlayState.CONTINUE;
            }

            state.setAndContinue(this.isAggressive() ? RUN : WALK);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }
}
