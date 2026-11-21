package com.example.spd.item;

import com.example.spd.entity.GrudgeFlameTornadoEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 怨铸剑的重击：蓄力后沿视线释放贴地烈焰龙卷风。 */
public class GrudgeForgedSwordItem extends SwordItem {
    private static final int REQUIRED_CHARGE_TICKS = 30;
    private static final int MAX_USE_TICKS = 72_000;

    public GrudgeForgedSwordItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return MAX_USE_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
        if (!(user instanceof Player player) || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int chargeTicks = getUseDuration(stack, user) - timeLeft;
        if (chargeTicks < REQUIRED_CHARGE_TICKS) {
            return;
        }

        Vec3 direction = player.getLookAngle().multiply(1.0D, 0.0D, 1.0D).normalize();
        if (direction.lengthSqr() < 1.0E-6D) {
            return;
        }

        GrudgeFlameTornadoEntity tornado = new GrudgeFlameTornadoEntity(serverLevel, player, direction);
        serverLevel.addFreshEntity(tornado);
        serverLevel.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.BLAZE_SHOOT,
                SoundSource.PLAYERS,
                1.2F,
                0.65F + player.getRandom().nextFloat() * 0.12F);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.spd.grudge_forged_sword.desc"));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
