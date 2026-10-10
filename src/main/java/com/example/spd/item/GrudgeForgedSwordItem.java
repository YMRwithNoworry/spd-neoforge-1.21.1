package com.example.spd.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * A sword forged from grudge ingots; it no longer disrupts dreamer teleports.
 */
public class GrudgeForgedSwordItem extends SwordItem {

    public GrudgeForgedSwordItem(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.spd.grudge_forged_sword.desc"));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
