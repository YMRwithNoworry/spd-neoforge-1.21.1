package com.example.spd.item;

import com.example.spd.Spd;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;

public final class CloningChamberItem extends Item {
    public CloningChamberItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var ground = context.getClickedPos();
        var feet = ground.above();
        if (context.getClickedFace() != Direction.UP || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
                || level.isOutsideBuildHeight(feet.above(2)) || !level.getWorldBorder().isWithinBounds(feet)) {
            return InteractionResult.FAIL;
        }
        var space = new AABB(feet).expandTowards(0, 2, 0);
        if (!level.noCollision(space) || !level.getEntities((Entity) null, space, e -> !e.isSpectator() && e.isPickable()).isEmpty()
                || level.containsAnyLiquid(space)) return InteractionResult.FAIL;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        var chamber = Spd.CLONING_CHAMBER.get().create(level);
        if (chamber == null) return InteractionResult.FAIL;
        chamber.moveTo(feet, context.getHorizontalDirection().toYRot(), 0);
        chamber.setYBodyRot(chamber.getYRot());
        chamber.setYHeadRot(chamber.getYRot());
        if (!level.addFreshEntity(chamber)) return InteractionResult.FAIL;
        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.CONSUME;
    }
}
