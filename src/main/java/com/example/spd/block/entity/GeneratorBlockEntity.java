package com.example.spd.block.entity;

import com.example.spd.Spd;
import com.example.spd.block.GeneratorBlock;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ProgressBar;
import com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import dev.vfyjxf.taffy.style.FlexDirection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredItem;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class GeneratorBlockEntity extends BlockEntity implements GeoBlockEntity {
    private static final List<DeferredItem<Item>> MATERIALS =
            List.of(Spd.BATTERY_PACK, Spd.NUT_BOLT, Spd.STEEL_PLATE, Spd.WIRE);
    private static final int REQUIRED = 12;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    public final SimpleContainer parts = new SimpleContainer(MATERIALS.size()) {
        @Override
        public int getMaxStackSize() {
            return REQUIRED;
        }

        @Override
        public boolean canPlaceItem(int index, ItemStack stack) {
            return stack.is(MATERIALS.get(index).get());
        }
    };

    public GeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(Spd.GENERATOR_BE.get(), pos, state);
        parts.addListener(container -> {
            setChanged();
            if (level == null || level.isClientSide || isRemoved() || getBlockState().getValue(GeneratorBlock.ASSEMBLED)) return;
            for (int i = 0; i < MATERIALS.size(); i++) {
                if (!parts.canPlaceItem(i, parts.getItem(i)) || parts.getItem(i).getCount() != REQUIRED) return;
            }
            // Invalidate every viewer's menu before the materials can be taken back.
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(GeneratorBlock.ASSEMBLED, true));
            parts.getItems().clear();
        });
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, parts.getItems(), registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, parts.getItems(), registries);
    }

    public ModularUI createUI(Player player) {
        var root = new UIElement().layout(layout -> layout.width(184).paddingAll(8).gapAll(6)).addClass("panel_bg");
        root.addChild(new Label().setText(Component.translatable("gui.spd.generator")));
        var row = new UIElement().layout(layout -> layout.flexDirection(FlexDirection.ROW).gapAll(2));
        for (int i = 0; i < MATERIALS.size(); i++) {
            int index = i;
            var slot = new Slot(parts, index, 0, 0) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !isRemoved() && !getBlockState().getValue(GeneratorBlock.ASSEMBLED)
                            && parts.canPlaceItem(index, stack);
                }
            };
            var icon = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID,
                    "textures/item/" + MATERIALS.get(i).getId().getPath() + ".png");
            var input = new ItemSlot(slot).slotStyle(style -> style
                    .slotOverlay(SpriteTexture.of(icon).setColor(0x88FFFFFF)).showSlotOverlayOnlyEmpty(true));
            input.layout(layout -> layout.marginLeft(10));
            var count = new Label().bindDataSource(SupplierDataSource.of(() ->
                    Component.literal(parts.getItem(index).getCount() + "/" + REQUIRED)));
            count.layout(layout -> layout.marginLeft(7));
            row.addChild(new UIElement().layout(layout -> layout.width(40).gapAll(3)).addChildren(input, count));
        }
        var progress = new ProgressBar().setRange(0, REQUIRED * MATERIALS.size())
                .bindDataSource(SupplierDataSource.of(() ->
                        (float) parts.getItems().stream().mapToInt(ItemStack::getCount).sum()));
        progress.label(label -> label.setDisplay(false));
        progress.layout(layout -> layout.widthPercent(100).height(10));
        root.addChildren(row, progress, new InventorySlots());
        return new ModularUI(UI.of(root, StylesheetManager.INSTANCE.getStylesheetSafe(StylesheetManager.GDP)), player);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
