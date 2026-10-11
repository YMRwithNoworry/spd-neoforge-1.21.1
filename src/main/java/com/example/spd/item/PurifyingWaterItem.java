package com.example.spd.item;

import com.example.spd.Spd;
import com.example.spd.effect.PurifiedEffect;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import com.example.spd.infection.EntityInfectionState;
import com.example.spd.infection.WorldInfectionData;
import com.example.spd.infection.InfectionEvidence;
import com.example.spd.infection.InfectionStage;
import com.example.spd.block.ResonanceNodeBlock;

/**
 * 净水药水：饮下后立刻清除溺怨，并在 90 秒内免疫溺怨积累。
 */
public class PurifyingWaterItem extends Item {

    public PurifyingWaterItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            player.removeEffect(Spd.DROWNING_GRUDGE);
            EntityInfectionState.reduceExposure(player, 50, level.getGameTime());
            player.addEffect(new MobEffectInstance(
                    Spd.PURIFIED, PurifiedEffect.DURATION_TICKS, 0, false, true, true));
            level.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.BOTTLE_EMPTY,
                    SoundSource.PLAYERS,
                    0.8F,
                    1.2F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
                player.addItem(new ItemStack(Items.GLASS_BOTTLE));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        var infection = WorldInfectionData.get(level);
        if (state.getBlock() instanceof ResonanceNodeBlock
                && state.getValue(ResonanceNodeBlock.ACTIVE)) {
            infection.nodeRemoved(level, pos, true);
            if (infection.stage() == InfectionStage.INVERSE_CATASTROPHE) {
                infection.recordFinaleOutcome(level, pos, InfectionEvidence.FINAL_STABILIZED);
            }
            level.setBlock(pos, state.setValue(ResonanceNodeBlock.ACTIVE, false), 3);
        } else if (infection.pressure(level, pos) > 0) {
            infection.changePressure(level, pos, -25);
        } else {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player != null) {
            EntityInfectionState.reduceExposure(player, 25, level.getGameTime());
            player.removeEffect(Spd.DROWNING_GRUDGE);
            player.addEffect(new MobEffectInstance(
                    Spd.PURIFIED, PurifiedEffect.DURATION_TICKS, 0, false, true, true));
        }
        if (player != null && !player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
            player.addItem(new ItemStack(Items.GLASS_BOTTLE));
        }
        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.8F, 0.9F);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.spd.purifying_water.desc").withStyle(ChatFormatting.AQUA));
    }
}
