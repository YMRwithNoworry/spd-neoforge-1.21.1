package com.example.spd.item;

import com.example.spd.Spd;
import com.example.spd.entity.BranchEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class LightningSaltCrystalItem extends Item {
    public LightningSaltCrystalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.getDifficulty() == Difficulty.PEACEFUL) return InteractionResultHolder.fail(stack);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        BranchEntity branch = Spd.BRANCH.get().create(server);
        if (branch == null) return InteractionResultHolder.fail(stack);
        for (int i = 0; i < 12; i++) {
            Vec3 offset = Vec3.directionFromRotation(0, player.getYRot() + 30 * i).scale(9.5);
            Vec3 pos = player.position().add(offset).add(0, 6.5, 0);
            branch.moveTo(pos.x, pos.y, pos.z, player.getYRot() + 30 * i + 180, 0);
            if (pos.y + branch.getBbHeight() > level.getMaxBuildHeight()
                    || !level.getWorldBorder().isWithinBounds(branch.getBoundingBox())
                    || !server.noCollision(branch) || server.containsAnyLiquid(branch.getBoundingBox())) continue;
            if (!server.addFreshEntity(branch)) break;
            stack.consume(1, player);
            server.playSound(null, branch.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER,
                    SoundSource.HOSTILE, 1, 1.25F);
            return InteractionResultHolder.success(stack);
        }
        return InteractionResultHolder.fail(stack);
    }
}
