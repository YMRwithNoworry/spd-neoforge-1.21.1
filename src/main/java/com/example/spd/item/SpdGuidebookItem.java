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

/**
 * 《怨念纪要》—— SPD 的游戏内介绍书，靠可选的 Ageratum 手册框架打开。
 *
 * <p>书本内容本身是纯资源（{@code assets/spd/ageratum/<lang>/*.md}），这个物品只负责"叫 Ageratum 打开它"。
 * 没装 Ageratum 时物品依然存在、依然能拿在手里，只是点开没有反应，悬停提示里会说明需要手册模组 ——
 * 这样"可选依赖"对玩家是可见的、可解释的，而不是一个坏了的东西。</p>
 */
public final class SpdGuidebookItem extends Item {

    public SpdGuidebookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // 打开界面这件事由 Ageratum 自己同步给客户端，所以只在服务端触发。
        if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            if (AgeratumCompat.openGuide(serverPlayer)) {
                return InteractionResultHolder.success(stack);
            }
        }
        return AgeratumCompat.available()
                ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
                : InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            List<Component> tooltip,
            TooltipFlag flag) {
        if (AgeratumCompat.available()) {
            tooltip.add(Component.translatable("item.spd.guidebook.hint").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("item.spd.guidebook.missing").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
