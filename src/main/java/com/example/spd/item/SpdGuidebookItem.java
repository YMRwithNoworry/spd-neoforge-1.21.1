package com.example.spd.item;

import com.example.spd.compat.ageratum.AgeratumCompat;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** 怨念纪要：优先使用兼容框架，否则打开原生阅读界面。 */
public final class SpdGuidebookItem extends Item {

    public SpdGuidebookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // 由服务端确认使用物品，再选择兼容框架或原生阅读界面。
        if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            if (!AgeratumCompat.openGuide(serverPlayer)) {
                com.example.spd.network.BloodRainPayloads.CHANNEL.send(
                        net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> serverPlayer),
                        new com.example.spd.network.GuidebookPayload());
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            net.minecraft.world.level.Level context,
            List<Component> tooltip,
            TooltipFlag flag) {
        tooltip.add(Component.translatable("item.spd.guidebook.hint").withStyle(ChatFormatting.GRAY));
    }
}
