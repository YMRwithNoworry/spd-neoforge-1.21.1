package com.example.spd.item;

import java.util.Arrays;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SocketCrystalItem extends Item {
    private final SocketCrystal crystal;

    public SocketCrystalItem(Properties properties, SocketCrystal crystal) {
        super(properties);
        this.crystal = crystal;
    }

    public static List<DeferredItem<SocketCrystalItem>> registerAdditional(DeferredRegister.Items items) {
        return Arrays.stream(SocketCrystal.values())
                .filter(crystal -> crystal != SocketCrystal.ADAPTATION_BREAKER)
                .map(crystal -> items.registerItem(crystal.itemId(), properties -> new SocketCrystalItem(properties, crystal)))
                .toList();
    }

    static SocketCrystal fromStack(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof SocketCrystalItem item ? item.crystal : null;
    }
}
