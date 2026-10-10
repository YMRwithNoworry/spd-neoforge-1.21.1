package com.example.spd.menu;

import com.example.spd.Spd;
import com.example.spd.block.entity.DarkErosionReactionVesselBlockEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 18 格机器库存与玩家库存，数值只由服务端结算。 */
public final class ReactionVesselMenu extends AbstractContainerMenu {
    private static final int MACHINE_SLOTS = DarkErosionReactionVesselBlockEntity.SLOT_COUNT;
    private final Container container;
    private final ContainerData data;
    public ReactionVesselMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, new SimpleContainer(MACHINE_SLOTS) {
            @Override public boolean canPlaceItem(int slot, ItemStack stack) {
                return DarkErosionReactionVesselBlockEntity.isAcceptedInput(slot, stack);
            }
        }, new SimpleContainerData(2));
    }
    public ReactionVesselMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(Spd.REACTION_VESSEL_MENU.get(), id);
        checkContainerSize(container, MACHINE_SLOTS);
        checkContainerDataCount(data, 2);
        this.container = container;
        this.data = data;
        container.startOpen(inventory.player);
        addSlot(new Slot(container, 0, 12, 28) {
            @Override public boolean mayPlace(ItemStack stack) { return container.canPlaceItem(0, stack); }
        });
        addSlot(new Slot(container, 1, 12, 55) {
            @Override public boolean mayPlace(ItemStack stack) { return container.canPlaceItem(1, stack); }
        });
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                addSlot(new Slot(container, 2 + row * 4 + col, 106 + col * 18, 20 + row * 18) {
                    @Override public boolean mayPlace(ItemStack stack) { return false; }
                });
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 12 + col * 18, 114 + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 12 + col * 18, 172));
        addDataSlots(data);
    }
    public int getProgress() { return data.get(0); }
    public int getFuelTime() { return data.get(1); }
    @Override public boolean stillValid(Player player) { return container.stillValid(player); }
    @Override public void removed(Player player) { super.removed(player); container.stopOpen(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < MACHINE_SLOTS) {
            if (!moveItemStackTo(stack, MACHINE_SLOTS, slots.size(), true)) return ItemStack.EMPTY;
        } else if (container.canPlaceItem(0, stack)) {
            if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        } else if (container.canPlaceItem(1, stack)) {
            if (!moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
        } else if (index < MACHINE_SLOTS + 27) {
            if (!moveItemStackTo(stack, MACHINE_SLOTS + 27, slots.size(), false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, MACHINE_SLOTS, MACHINE_SLOTS + 27, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }
}
