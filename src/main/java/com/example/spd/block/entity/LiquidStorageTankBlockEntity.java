package com.example.spd.block.entity;

import com.example.spd.Spd;
import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ProgressBar;
import com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import com.lowdragmc.lowdraglib2.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib2.syncdata.holder.blockentity.ISyncPersistRPCBlockEntity;
import com.lowdragmc.lowdraglib2.syncdata.storage.FieldManagedStorage;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class LiquidStorageTankBlockEntity extends BlockEntity
        implements Container, ISyncPersistRPCBlockEntity, GeoBlockEntity {
    public static final int INPUT_SLOT = 0;
    public static final int BUCKET_VOLUME = 1000;
    public static final int FLUID_CAPACITY = BUCKET_VOLUME * 3;

    private static final int FLUID_NONE = 0;
    private static final int FLUID_WATER = 1;
    private static final int FLUID_LAVA = 2;
    private static final int FLUID_MILK = 3;

    private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private final FieldManagedStorage syncStorage = new FieldManagedStorage(this);

    @Persisted
    @DescSynced
    private int fluidAmount;

    @Persisted
    @DescSynced
    private int fluidType;

    public LiquidStorageTankBlockEntity(BlockPos pos, BlockState state) {
        super(Spd.LIQUID_STORAGE_TANK_BE.get(), pos, state);
    }

    @Override
    public FieldManagedStorage getSyncStorage() {
        return syncStorage;
    }

    public int getFluidAmount() {
        return fluidAmount;
    }

    public float getFillRatio() {
        return (float) fluidAmount / FLUID_CAPACITY;
    }

    public static int fluidBarColor(int fluidType) {
        return switch (fluidType) {
            case FLUID_WATER -> 0xFF398EFF;
            case FLUID_LAVA -> 0xFFFF7A24;
            case FLUID_MILK -> 0xFFFFF3D1;
            default -> 0xFF777777;
        };
    }

    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        UIElement root = new UIElement()
                .layout(layout -> layout.width(218).paddingAll(8).gapAll(5))
                .addClass("panel_bg");
        root.addChild(new Label().setText(Component.translatable("block.spd.liquid_storage_tank")));

        UIElement storageRow = new UIElement()
                .layout(layout -> layout.widthPercent(100).height(48).flexDirection(FlexDirection.ROW).gapAll(10));
        UIElement inputColumn = new UIElement()
                .layout(layout -> layout.width(36).flexDirection(FlexDirection.COLUMN).gapAll(4));
        inputColumn.addChild(new Label().setText(Component.translatable("gui.spd.liquid_storage_tank.bucket")));
        inputColumn.addChild(new ItemSlot(inputSlot()).layout(layout -> layout.width(20).height(20)));

        UIElement gaugeColumn = new UIElement()
                .layout(layout -> layout.width(154).flexDirection(FlexDirection.COLUMN).gapAll(4));
        Label amountLabel = new Label() {
            private int lastFluidAmount = -1;
            private int lastFluidType = -1;

            @Override
            public void screenTick() {
                super.screenTick();
                if (lastFluidAmount != fluidAmount || lastFluidType != fluidType) {
                    setText(fluidAmountText());
                    lastFluidAmount = fluidAmount;
                    lastFluidType = fluidType;
                }
            }
        };
        amountLabel.setText(fluidAmountText());

        ProgressBar fluidBar = new ProgressBar() {
            private int lastColor = Integer.MIN_VALUE;

            @Override
            public void screenTick() {
                super.screenTick();
                int color = fluidBarColor(fluidType);
                if (color != lastColor) {
                    bar.style(style -> style.backgroundTexture(new ColorRectTexture(color)));
                    lastColor = color;
                }
            }
        };
        fluidBar.setRange(0, FLUID_CAPACITY)
                .bindDataSource(SupplierDataSource.of(() -> (float) fluidAmount));
        fluidBar.bar(bar -> bar.style(style -> style.backgroundTexture(new ColorRectTexture(fluidBarColor(fluidType)))));
        fluidBar.layout(layout -> layout.widthPercent(100).height(18));
        gaugeColumn.addChildren(amountLabel, fluidBar);
        storageRow.addChildren(inputColumn, gaugeColumn);

        root.addChild(storageRow);
        root.addChild(new InventorySlots().layout(layout -> layout.marginTop(2)));
        return new ModularUI(
                UI.of(root, StylesheetManager.INSTANCE.getStylesheetSafe(StylesheetManager.GDP)),
                holder.player);
    }

    private Component fluidAmountText() {
        String fluidNameKey = switch (fluidType) {
            case FLUID_WATER -> "gui.spd.liquid_storage_tank.water";
            case FLUID_LAVA -> "gui.spd.liquid_storage_tank.lava";
            case FLUID_MILK -> "gui.spd.liquid_storage_tank.milk";
            default -> "gui.spd.liquid_storage_tank.empty";
        };
        return Component.translatable(
                "gui.spd.liquid_storage_tank.amount",
                Component.translatable(fluidNameKey),
                fluidAmount,
                FLUID_CAPACITY);
    }

    private Slot inputSlot() {
        return new Slot(this, INPUT_SLOT, 0, 0) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return canPlaceItem(INPUT_SLOT, stack);
            }
        };
    }

    private boolean canAcceptBucket(ItemStack stack) {
        int incomingFluidType = fluidTypeFor(stack);
        return incomingFluidType != FLUID_NONE
                && items.get(INPUT_SLOT).isEmpty()
                && fluidAmount + BUCKET_VOLUME <= FLUID_CAPACITY
                && (fluidAmount == 0 || fluidType == incomingFluidType);
    }

    private static int fluidTypeFor(ItemStack stack) {
        if (stack.is(Items.WATER_BUCKET)) {
            return FLUID_WATER;
        }
        if (stack.is(Items.LAVA_BUCKET)) {
            return FLUID_LAVA;
        }
        if (stack.is(Items.MILK_BUCKET)) {
            return FLUID_MILK;
        }
        return FLUID_NONE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.get(INPUT_SLOT).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == INPUT_SLOT && !stack.isEmpty() && level != null && !level.isClientSide) {
            if (canAcceptBucket(stack)) {
                fluidType = fluidTypeFor(stack);
                fluidAmount += BUCKET_VOLUME;
                items.set(INPUT_SLOT, new ItemStack(Items.BUCKET));
                setChanged();
                return;
            }
        }
        items.set(slot, stack);
        stack.limitSize(getMaxStackSize());
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return level != null
                && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(
                                worldPosition.getX() + 0.5,
                                worldPosition.getY() + 0.5,
                                worldPosition.getZ() + 0.5)
                        <= 64.0;
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == INPUT_SLOT && canAcceptBucket(stack);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("FluidAmount", fluidAmount);
        tag.putInt("FluidType", fluidType);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        fluidAmount = Math.clamp(tag.getInt("FluidAmount"), 0, FLUID_CAPACITY);
        fluidType = fluidAmount == 0 ? FLUID_NONE : tag.getInt("FluidType");
        if (fluidType < FLUID_WATER || fluidType > FLUID_MILK) {
            fluidAmount = 0;
            fluidType = FLUID_NONE;
        }
    }
}
