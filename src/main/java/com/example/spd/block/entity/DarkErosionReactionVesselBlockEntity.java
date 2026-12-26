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
    public static final int SALT_PER_LIGHTNING_CRYSTAL = 4;
    public static final int THORNS_PER_CONDENSATE = 4;

    // ---------- 黯金沉泥的副产物表（对外可见，EMI 页面直接复用同一份数据） ----------

    /**
     * 一次加工附赠副产物的概率：80% 出 1 种，20% 什么都没有。
     *
     * <p><b>反应釜的所有配方都吃这张表</b>（需求："让反应釜加工所有物品都有副产物"）。黯金沉泥特殊在
     * 它<b>没有主产物</b>——整轮加工就是一次副产物掷骰，所以这里的 20% 对它是"什么都没有"，
     * 对其余配方只是"这一轮没有附赠品"，主产物照出。</p>
     */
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

    // ---------- 原版粗矿物的加工表（对外可见，EMI 页面直接复用同一份数据） ----------

    /**
     * 原版三种粗矿物 → 对应锭，1:1（与原版熔炉一致）。
     *
     * <p>反应釜做这件事比高炉慢一倍（10 秒 vs 5 秒）、燃料效率也只有一半，换来的是每轮都有
     * {@link #BYPRODUCT_CHANCE} 的概率附赠一份副产物 —— 所以它是"拿时间换副产物"，不是替代熔炉。</p>
     *
     * <p>用 {@code List<Map.Entry>} 而不是 {@code Map.of}：EMI 页面按这个顺序排配方，必须是稳定顺序
     * （{@code Map.of} 的迭代顺序是不保证的）。</p>
     */
    private static final java.util.List<java.util.Map.Entry<Item, Item>> VANILLA_RAW_ORES =
            java.util.List.of(
                    java.util.Map.entry(Items.RAW_IRON, Items.IRON_INGOT),
                    java.util.Map.entry(Items.RAW_COPPER, Items.COPPER_INGOT),
                    java.util.Map.entry(Items.RAW_GOLD, Items.GOLD_INGOT));

    /** 原版粗矿物加工表（粗矿物 → 锭），顺序稳定。 */
    public static java.util.List<java.util.Map.Entry<Item, Item>> vanillaRawOres() {
        return VANILLA_RAW_ORES;
    }

    /**
     * 输入若是原版粗矿物，返回它该炼成的锭；不是则返回 {@code null}。
     *
     * <p>白名单（{@link #canPlaceItem}）与加工结果（{@link #getProcessResult()}）都走这里 ——
     * 两边各写一遍的话，很容易出现"能放进去但不加工"或者反过来"加工得了但放不进去"。</p>
     */
    @Nullable
    public static Item rawOreSmeltingResult(ItemStack stack) {
        for (java.util.Map.Entry<Item, Item> rawOre : VANILLA_RAW_ORES) {
            if (stack.is(rawOre.getKey())) {
                return rawOre.getValue();
            }
        }
        return null;
    }

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    private final FieldManagedStorage syncStorage = new FieldManagedStorage(this);

    @Persisted
    @DescSynced
    private int progress;

    @DescSynced
    private boolean processing;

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
        int previousProgress = progress;
        int previousFuelTime = fuelTime;
        boolean previousProcessing = processing;
        boolean canProcess = canProcess();
        if (fuelTime <= 0 && canProcess && getItem(FUEL_SLOT).is(Items.COAL)) {
            fuelTime = COAL_BURN_TIME;
            getItem(FUEL_SLOT).shrink(1);
        }

        processing = canProcess && fuelTime > 0;
        if (processing) {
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
        if (progress != previousProgress || fuelTime != previousFuelTime || processing != previousProcessing) {
            setChanged();
        }
    }

    /**
     * 能否开始 / 继续一轮加工。
     *
     * <p><b>所有配方都可能附赠副产物</b>（见 {@link #completeProcess()}），而副产物需要一个空槽位落袋，
     * 所以这里统一要求"至少有一个空输出槽"——这条判据原本只有黯金沉泥在用，现在推广到全部配方。</p>
     *
     * <p>主产物若没法并入已有的同类堆，它自己也要占一个空槽，那就得留两个（一个给主产物、一个给副产物），
     * 否则副产物掷中了却没地方放，会被白白丢掉。代价是输出区只剩一个空槽、且主产物又不能合并时，
     * 反应釜会停下来等玩家取货——这是刻意的：宁可停，也不要悄悄吞掉产出。</p>
     */
    private boolean canProcess() {
        ItemStack input = getItem(INPUT_SLOT);
        if (input.isEmpty()) {
            return false;
        }
        if (input.is(Spd.DARK_GOLD_SILT_ITEM.get())) {
            // 黯金沉泥没有主产物，整轮就是一次副产物掷骰，一个空槽足够。
            return countEmptyOutputSlots(1) > 0;
        }
        ItemStack result = getProcessResult();
        if (result.isEmpty()) {
            return false;
        }
        return canMergeInto(result)
                ? countEmptyOutputSlots(1) > 0
                : countEmptyOutputSlots(2) >= 2;
    }

    /**
     * 一轮加工结算，两条路：
     *
     * <ul>
     *   <li><b>黯金沉泥</b>没有主产物，整轮就是一次副产物掷骰（消耗输入 → 掷骰 → 80% 出 1 种）。</li>
     *   <li><b>其余配方</b>先出主产物，再额外附赠一次同样的副产物掷骰
     *       （需求："让反应釜加工所有物品都有副产物"）。</li>
     * </ul>
     */
    private void completeProcess() {
        ItemStack input = getItem(INPUT_SLOT);
        if (input.is(Spd.DARK_GOLD_SILT_ITEM.get())) {
            // 黯金沉泥：消耗输入之后才掷骰 —— 80% 出 1 种副产物（钻石 5%、下界合金锭 1%、
            // 其余 74% 由 11 种常见副产物平分，常见的那档每次 1～2 个），20% 无产出。
            input.shrink(1);
            if (input.isEmpty()) {
                setItem(INPUT_SLOT, ItemStack.EMPTY);
            }
            setChanged();
            ItemStack rolled = rollByproduct();
            if (rolled != null && insertOutput(rolled)) {
                SpdAdvancements.awardNearby(
                        level,
                        worldPosition.getX() + 0.5D,
                        worldPosition.getY() + 0.5D,
                        worldPosition.getZ() + 0.5D,
                        8.0D,
                        SpdAdvancements.SILT_GAMBLE);
            }
            return;
        }
        ItemStack result = getProcessResult();
        int requiredInputCount = getRequiredInputCount();
        if (result.isEmpty() || getItem(INPUT_SLOT).getCount() < requiredInputCount) {
            return;
        }
        // 主产物优先：放不下就整轮作废、输入不消耗（canProcess() 已保证正常情况下放得下）。
        if (!insertOutput(result)) {
            return;
        }
        getItem(INPUT_SLOT).shrink(requiredInputCount);
        // 所有配方都附赠副产物（需求："让反应釜加工所有物品都有副产物"）。
        // 掷中但输出区恰好被主产物占满时只能丢掉 —— 这是刻意的：主产物绝不能因为副产物而丢失。
        ItemStack byproduct = rollByproduct();
        if (byproduct != null) {
            insertOutput(byproduct);
        }
        setChanged();
    }

    /** 输出区还剩几个空槽；只统计到当前判定所需的上限。 */
    private int countEmptyOutputSlots(int limit) {
        int empty = 0;
        for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
            if (getItem(slot).isEmpty() && ++empty >= limit) {
                return empty;
            }
        }
        return empty;
    }

    /** 输出区里有没有能再吃下这一摞的同类堆。 */
    private boolean canMergeInto(ItemStack stack) {
        for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
            ItemStack output = getItem(slot);
            if (!output.isEmpty()
                    && ItemStack.isSameItemSameComponents(output, stack)
                    && output.getCount() + stack.getCount() <= Math.min(getMaxStackSize(), output.getMaxStackSize())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 把一摞产物放进输出区：优先并入已有的同类堆，其次占用空槽。
     *
     * <p>抽出来是因为现在有两个调用方（主产物与副产物），而且 {@link #canProcess()} 的判据也要问
     * 同样的问题（"还塞得下吗"）—— 三处必须用同一套规则，否则会出现"判据说放得下、实际放不下"。</p>
     *
     * @return 是否放下了；返回 {@code false} 表示输出区已满
     */
    private boolean insertOutput(ItemStack stack) {
        for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
            ItemStack output = getItem(slot);
            if (!output.isEmpty()
                    && ItemStack.isSameItemSameComponents(output, stack)
                    && output.getCount() + stack.getCount() <= Math.min(getMaxStackSize(), output.getMaxStackSize())) {
                output.grow(stack.getCount());
                setChanged();
                return true;
            }
        }
        for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
            if (getItem(slot).isEmpty()) {
                setItem(slot, stack.copy());
                setChanged();
                return true;
            }
        }
        return false;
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
        // 原版粗矿物：粗铁 → 铁锭、粗铜 → 铜锭、粗金 → 金锭（1:1，与原版熔炉一致）。
        Item smelted = rawOreSmeltingResult(getItem(INPUT_SLOT));
        if (smelted != null) {
            return smelted.getDefaultInstance();
        }
        if (getItem(INPUT_SLOT).is(Spd.DARK_ERODED_LIQUID_GOLD_RAW.get())) {
            return Spd.DARK_ERODED_LIQUID_GOLD.get().getDefaultInstance();
        }
        if (getItem(INPUT_SLOT).is(Spd.GRUDGE_CONDENSATE.get())) {
            return Spd.GRUDGE_FORGED_POWDER.get().getDefaultInstance();
        }
        if (getItem(INPUT_SLOT).is(Spd.SALT_CRYSTAL.get())
                && getItem(INPUT_SLOT).getCount() >= SALT_PER_LIGHTNING_CRYSTAL) {
            return Spd.LIGHTNING_SALT_CRYSTAL.get().getDefaultInstance();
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
        if (getItem(INPUT_SLOT).is(Spd.SALT_CRYSTAL.get())) return SALT_PER_LIGHTNING_CRYSTAL;
        return getItem(INPUT_SLOT).is(Spd.GRUDGE_THORNS_ITEM.get()) ? THORNS_PER_CONDENSATE : 1;
    }

    public int getProgress() {
        return progress;
    }

    public boolean isProcessing() {
        return processing;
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
        if (slot == INPUT_SLOT) {
            // 改动点 2：输入白名单（黯蚀液金粗品 / 怨凝粒 / 怨棘 / 黯金沉泥）……
            if (stack.is(Spd.DARK_ERODED_LIQUID_GOLD_RAW.get())
                    || stack.is(Spd.GRUDGE_CONDENSATE.get())
                    || stack.is(Spd.SALT_CRYSTAL.get())
                    || stack.is(Spd.GRUDGE_THORNS_ITEM.get())
                    || stack.is(Spd.DARK_GOLD_SILT_ITEM.get())) {
                return true;
            }
            // ……再加上原版粗矿物。白名单漏了它的话，加工表里写了也白写：GUI 压根不让放进去。
            return rawOreSmeltingResult(stack) != null;
        }
        return slot == FUEL_SLOT && stack.is(Items.COAL);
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
