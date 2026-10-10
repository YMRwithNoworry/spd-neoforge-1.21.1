package com.example.spd.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class GrudgeBoneHandleItem extends Item {
    private static final int NAME_COLOR = 0xFFA500;

    public GrudgeBoneHandleItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return super.getName(stack).copy().withStyle(style -> style.withColor(NAME_COLOR));
    }
}
