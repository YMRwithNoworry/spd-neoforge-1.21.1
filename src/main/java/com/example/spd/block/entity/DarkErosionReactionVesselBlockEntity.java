package com.example.spd.block.entity;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class DarkErosionReactionVesselBlockEntity extends BlockEntity
        implements Container, ISyncPersistRPCBlockEntity, GeoBlockEntity {
    public static final int INPUT_SLOT = 0;
    public static final int FUEL_SLOT = 1;
    public static final int OUTPUT_START = 2;
    public static final int OUTPUT_SLOTS = 16;
    public static final int SLOT_COUNT = OUTPUT_START + OUTPUT_SLOTS;
    public static final int PROCESS_TIME = 200;
    private static final int COAL_BURN_TIME = 1600;

    /** 怨棘 → 怨凝粒的配比；对外可见，供配方查看器（EMI）复用同一份数据。 */
    public static final int THORNS_PER_CONDENSATE = 4;

    // ---------- 黯金沉泥的副产物表（对外可见，EMI 页面直接复用同一份数据） ----------

    /** 黯金沉泥是否出货：80% 出 1 种副产物，20% 什么都不出。 */
    public static final float BYPRODUCT_CHANCE = 0.8F;

    /** 稀有副产物：钻石 5%、下界合金锭 1%，两者每次固定只出 1 个。 */
    public static final float DIAMOND_CHANCE = 0.05F;

    public static final float NETHERITE_CHANCE = 0.01F;

    /** 稀有两档的产出物。 */
    public static final Item DIAMOND_BYPRODUCT = Items.DIAMOND;

    public static final Item NETHERITE_BYPRODUCT = Items.NETHERITE_INGOT;

    /**
     * 常见副产物的合计概率 = 80% − 5% − 1% = 74%，由 {@link #COMMON_BYPRODUCTS} 的 11 种平分
     * （每种约 6.7%），每次出 1～2 个。
     */
    public static final float COMMON_BYPRODUCT_CHANCE = BYPRODUCT_CHANCE - DIAMOND_CHANCE - NETHERITE_CHANCE;

    /** 常见副产物每次的产出上限（1 ～ 2 个）。 */
    private static final int COMMON_BYPRODUCT_MAX_COUNT = 2;

    /**
     * 常见副产物：4 种原版材料（金锭 / 铁锭 / 青金石 / 红石）+ 模组原有的 7 种矿石
     * （赤怨矿脉与六种恨意矿）= 11 种，等概率（数组长度即种类数）。
     */
    private static final Item[] COMMON_BYPRODUCTS = {
            Items.GOLD_INGOT,
            Items.IRON_INGOT,
            Items.LAPIS_LAZULI,
            Items.REDSTONE,
            Spd.SCARLET_GRUDGE_ORE_ITEM.get(),
            Spd.HATEFUL_EMERALD_ORE_ITEM.get(),
            Spd.HATEFUL_REDSTONE_ORE_ITEM.get(),
            Spd.HATEFUL_DIAMOND_ORE_ITEM.get(),
            Spd.HATEFUL_IRON_ORE_ITEM.get(),
            Spd.HATEFUL_LAPIS_ORE_ITEM.get(),
            Spd.HATEFUL_GOLD_ORE_ITEM.get(),
    };

    /**
     * 常见副产物清单（等概率，每次 1～2 个）。
     *
     * <p>返回不可变副本，配方查看器的 EMI 页面直接复用这里，避免出现第二份会漂移的硬编码列表。</p>
     */
    public static java.util.List<Item> commonByproducts() {
        return java.util.List.of(COMMON_BYPRODUCTS);
    }

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    private final FieldManagedStorage syncStorage = new FieldManagedStorage(this);

    @Persisted
    @DescSynced
    private int progress;

    @Persisted
    private int fuelTime;

    public DarkErosionReactionVesselBlockEntity(BlockPos pos, BlockState state) {
        super(Spd.DARK_EROSION_REACTION_VESSEL_BE.get(), pos, state);
    }

    @Override
    public FieldManagedStorage getSyncStorage() {
        return syncStorage;
    }

    public static void serverTick(
            Level level, BlockPos pos, BlockState state, DarkErosionReactionVesselBlockEntity vessel) {
        vessel.tickProcessing();
    }

    private void tickProcessing() {
        boolean canProcess = canProcess();
        if (fuelTime <= 0 && canProcess && getItem(FUEL_SLOT).is(Items.COAL)) {
            fuelTime = COAL_BURN_TIME;
            getItem(FUEL_SLOT).shrink(1);
            setChanged();
        }

        if (canProcess && fuelTime > 0) {
            progress++;
            if (progress >= PROCESS_TIME) {
                completeProcess();
                progress = 0;
            }
        } else if (!canProcess) {
            progress = 0;
        }

        if (fuelTime > 0) {
            fuelTime--;
        }
        setChanged();
    }

    private boolean canProcess() {
        // 改动点 4：黯金沉泥的实际产出在完成时才掷骰，这里只要求存在空输出槽（PLAN §5.3 / §8-R7）。
        if (getItem(INPUT_SLOT).is(Spd.DARK_GOLD_SILT_ITEM.get())) {
            for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
                if (getItem(slot).isEmpty()) {
                    return true;
                }
            }
            return false;
        }
        ItemStack result = getProcessResult();
        if (result.isEmpty()) {
            return false;
        }
        for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
            ItemStack output = getItem(slot);
            if (output.isEmpty()
                    || (ItemStack.isSameItemSameComponents(output, result)
                            && output.getCount() < Math.min(getMaxStackSize(), output.getMaxStackSize()))) {
                return true;
            }
        }
        return false;
    }

    private void completeProcess() {
        // 改动点 5：黯金沉泥在消耗输入之后才掷骰 —— 80% 出 1 种副产物（钻石 5%、下界合金锭 1%、
        // 其余 74% 由 11 种常见副产物平分，常见的那档每次 1～2 个），20% 无产出。
        ItemStack input = getItem(INPUT_SLOT);
        if (input.is(Spd.DARK_GOLD_SILT_ITEM.get())) {
            input.shrink(1);
            if (input.isEmpty()) {
                setItem(INPUT_SLOT, ItemStack.EMPTY);
            }
            setChanged();
            ItemStack rolled = rollByproduct();
            if (rolled != null) {
                for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
                    if (getItem(slot).isEmpty()) {
                        setItem(slot, rolled);
                        SpdAdvancements.awardNearby(
                                level,
                                worldPosition.getX() + 0.5D,
                                worldPosition.getY() + 0.5D,
                                worldPosition.getZ() + 0.5D,
                                8.0D,
                                SpdAdvancements.SILT_GAMBLE);
                        break;
                    }
                }
            }
            return;
        }
        ItemStack result = getProcessResult();
        int requiredInputCount = getRequiredInputCount();
        if (result.isEmpty() || getItem(INPUT_SLOT).getCount() < requiredInputCount) {
            return;
        }
        for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
            ItemStack output = getItem(slot);
            if (!output.isEmpty()
                    && ItemStack.isSameItemSameComponents(output, result)
                    && output.getCount() + result.getCount() <= Math.min(getMaxStackSize(), output.getMaxStackSize())) {
                output.grow(result.getCount());
                getItem(INPUT_SLOT).shrink(requiredInputCount);
                setChanged();
                return;
            }
        }
        for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
            if (getItem(slot).isEmpty()) {
                setItem(slot, result);
                getItem(INPUT_SLOT).shrink(requiredInputCount);
                setChanged();
                return;
            }
        }
    }

    /**
     * 掷一次副产物骰。
     *
     * <p>一次加工最多出 <b>1 种</b>副产物：先按 {@link #BYPRODUCT_CHANCE} 判断是否出货，掷中后再
     * 在「钻石 {@value #DIAMOND_CHANCE}」/「下界合金锭 {@value #NETHERITE_CHANCE}」/
     * 「常见副产物 {@link #COMMON_BYPRODUCT_CHANCE}」三档之间二选一，常见的那档每次 1～2 个。</p>
     *
     * @return 掷中的副产物；空手的那 20% 返回 {@code null}
     */
    @Nullable
    private ItemStack rollByproduct() {
        if (this.level == null) {
            return null;
        }
        RandomSource random = this.level.random;
        float roll = random.nextFloat();
        if (roll < COMMON_BYPRODUCT_CHANCE) {
            ItemStack stack =
                    COMMON_BYPRODUCTS[random.nextInt(COMMON_BYPRODUCTS.length)].getDefaultInstance();
            stack.setCount(1 + random.nextInt(COMMON_BYPRODUCT_MAX_COUNT));
            return stack;
        }
        if (roll < COMMON_BYPRODUCT_CHANCE + DIAMOND_CHANCE) {
            return DIAMOND_BYPRODUCT.getDefaultInstance();
        }
        if (roll < BYPRODUCT_CHANCE) {
            return NETHERITE_BYPRODUCT.getDefaultInstance();
        }
        return null;
    }

    private ItemStack getProcessResult() {
        if (getItem(INPUT_SLOT).is(Spd.DARK_ERODED_LIQUID_GOLD_RAW.get())) {
            return Spd.DARK_ERODED_LIQUID_GOLD.get().getDefaultInstance();
        }
        if (getItem(INPUT_SLOT).is(Spd.GRUDGE_CONDENSATE.get())) {
            return Spd.GRUDGE_FORGED_POWDER.get().getDefaultInstance();
        }
        if (getItem(INPUT_SLOT).is(Spd.GRUDGE_THORNS_ITEM.get())
                && getItem(INPUT_SLOT).getCount() >= THORNS_PER_CONDENSATE) {
            return Spd.GRUDGE_CONDENSATE.get().getDefaultInstance();
        }
        // 改动点 3：黯金沉泥只在这里给一个“代表物”（金锭），保证旧路径不会因为结果为空而失效；
        // 实际产出由 completeProcess() 的掷骰分支接管（PLAN §5.3 改动点 3）。
        if (getItem(INPUT_SLOT).is(Spd.DARK_GOLD_SILT_ITEM.get())) {
            return COMMON_BYPRODUCTS[0].getDefaultInstance();
        }
        return ItemStack.EMPTY;
    }

    private int getRequiredInputCount() {
        return getItem(INPUT_SLOT).is(Spd.GRUDGE_THORNS_ITEM.get()) ? THORNS_PER_CONDENSATE : 1;
    }

    public int getProgress() {
        return progress;
    }

    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        UIElement root = new UIElement()
                .layout(layout -> layout.width(220).paddingAll(8).gapAll(5))
                .addClass("panel_bg");
        root.addChild(new Label().setText(Component.translatable("block.spd.dark_erosion_reaction_vessel")));

        UIElement machineRow = new UIElement()
                .layout(layout -> layout.widthPercent(100).height(78).flexDirection(FlexDirection.ROW).gapAll(8));
        UIElement inputs = new UIElement()
                .layout(layout -> layout.width(20).flexDirection(FlexDirection.COLUMN).gapAll(6));
        inputs.addChildren(
                new ItemSlot(inputSlot(INPUT_SLOT)),
                new ItemSlot(inputSlot(FUEL_SLOT)));
        machineRow.addChild(inputs);
        ProgressBar progressBar = new ProgressBar()
                .setRange(0, PROCESS_TIME)
                .bindDataSource(SupplierDataSource.of(() -> (float) progress));
        progressBar.label(label -> label.setDisplay(false));
        progressBar.layout(layout -> layout.width(48).marginTop(31));
        machineRow.addChild(progressBar);

        UIElement outputGrid = new UIElement()
                .layout(layout -> layout.width(78).height(78).flexDirection(FlexDirection.COLUMN).gapAll(2));
        for (int row = 0; row < 4; row++) {
            UIElement outputRow = new UIElement()
                    .layout(layout -> layout.flexDirection(FlexDirection.ROW).gapAll(2));
            for (int col = 0; col < 4; col++) {
                outputRow.addChild(new ItemSlot(outputSlot(OUTPUT_START + row * 4 + col)));
            }
            outputGrid.addChild(outputRow);
        }
        machineRow.addChild(outputGrid);
        root.addChild(machineRow);
        root.addChild(new InventorySlots().layout(layout -> layout.marginTop(2)));
        return new ModularUI(
                UI.of(root, StylesheetManager.INSTANCE.getStylesheetSafe(StylesheetManager.GDP)),
                holder.player);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    private Slot inputSlot(int slot) {
        return new Slot(this, slot, 0, 0) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return canPlaceItem(slot, stack);
            }
        };
    }

    private Slot outputSlot(int slot) {
        return new Slot(this, slot, 0, 0) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        };
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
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
        // 改动点 2：输入白名单追加黯金沉泥（PLAN §5.3 改动点 2）。
        return slot == INPUT_SLOT
                ? stack.is(Spd.DARK_ERODED_LIQUID_GOLD_RAW.get())
                        || stack.is(Spd.GRUDGE_CONDENSATE.get())
                        || stack.is(Spd.GRUDGE_THORNS_ITEM.get())
                        || stack.is(Spd.DARK_GOLD_SILT_ITEM.get())
                : slot == FUEL_SLOT && stack.is(Items.COAL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
    }
}
