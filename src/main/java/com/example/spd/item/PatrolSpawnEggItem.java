package com.example.spd.item;

import com.example.spd.Spd;
import com.example.spd.entity.SoldierPatrols;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.gameevent.GameEvent;

// Keep the single soldier's spawn egg as the canonical egg for pick-block and spawners.
public final class PatrolSpawnEggItem extends Item {
    public PatrolSpawnEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos clicked = context.getClickedPos();
        BlockPos anchor = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty()
                ? clicked : clicked.relative(context.getClickedFace());
        var player = context.getPlayer();
        if (!SoldierPatrols.spawnFromEgg(level, anchor, context.getHorizontalDirection().getOpposite())) {
            if (player != null) player.displayClientMessage(Component.translatable("message.spd.patrol_spawn_failed"), true);
            return InteractionResult.FAIL;
        }
        context.getItemInHand().consume(1, player);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, anchor);
        return InteractionResult.CONSUME;
    }

    public static void registerDispenser() {
        DispenserBlock.registerBehavior(Spd.PATROL_SPAWN_EGG.get(), (source, stack) -> {
            Direction face = source.state().getValue(DispenserBlock.FACING);
            BlockPos anchor = source.pos().relative(face);
            Direction heading = face.getAxis().isVertical() ? Direction.NORTH : face.getOpposite();
            if (SoldierPatrols.spawnFromEgg(source.level(), anchor, heading)) {
                stack.shrink(1);
                source.level().gameEvent(GameEvent.ENTITY_PLACE, anchor, GameEvent.Context.of(source.state()));
            }
            return stack;
        });
    }
}
