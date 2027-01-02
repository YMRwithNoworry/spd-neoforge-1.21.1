package com.example.spd.block.entity;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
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
import com.lowdragmc.lowdraglib2.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib2.syncdata.holder.blockentity.ISyncPersistRPCBlockEntity;
import com.lowdragmc.lowdraglib2.syncdata.storage.FieldManagedStorage;
import dev.vfyjxf.taffy.style.FlexDirection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
    private static final int OUTPUT_END = OUTPUT_START + OUTPUT_SLOTS;
    // 旧存档的原料、燃料和产物仍占 0、1、2..17，新增原料格追加在末尾。
    private static final int[] INPUTS = {INPUT_SLOT, 18, 19, 20, 21, 22, 23, 24, 25};
    public static final int SLOT_COUNT = OUTPUT_END + INPUTS.length - 1;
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

    @Nullable
    public static Item rawOreSmeltingResult(ItemStack stack) {
        for (java.util.Map.Entry<Item, Item> rawOre : VANILLA_RAW_ORES) {
            if (stack.is(rawOre.getKey())) {
                return rawOre.getValue();
            }
        }
        return null;
    }

    public record Material(Item item, int count) {}

    public record Process(String id, List<Material> inputs, Item output, int count) {
        private Process(String id, Item input, int amount, Item output, int count) {
            this(id, List.of(new Material(input, amount)), output, count);
        }

        public boolean hasMainOutput() {
            return output != Items.AIR;
        }
    }

    private static final List<Process> PROCESSES = buildProcesses();
    private static final Map<Item, Process> BY_INPUT = new HashMap<>();

    static {
        for (Process process : PROCESSES) {
            for (Material input : process.inputs()) {
                BY_INPUT.put(input.item(), process);
            }
        }
    }

    public static List<Process> processes() {
        return PROCESSES;
    }

    private static List<Process> buildProcesses() {
        List<Process> recipes = new ArrayList<>();
        recipes.add(new Process("dark_eroded_liquid_gold", Spd.DARK_ERODED_LIQUID_GOLD_RAW.get(), 1,
                Spd.DARK_ERODED_LIQUID_GOLD.get(), 1));
        recipes.add(new Process("grudge_forged_powder", Spd.GRUDGE_CONDENSATE.get(), 1,
                Spd.GRUDGE_FORGED_POWDER.get(), 1));
        recipes.add(new Process("lightning_salt_crystal", Spd.SALT_CRYSTAL.get(), SALT_PER_LIGHTNING_CRYSTAL,
                Spd.LIGHTNING_SALT_CRYSTAL.get(), 1));
        recipes.add(new Process("grudge_condensate", Spd.GRUDGE_THORNS_ITEM.get(), THORNS_PER_CONDENSATE,
                Spd.GRUDGE_CONDENSATE.get(), 1));
        for (var ore : vanillaRawOres()) {
            recipes.add(new Process(BuiltInRegistries.ITEM.getKey(ore.getKey()).getPath(),
                    ore.getKey(), 1, ore.getValue(), 1));
        }
        recipes.add(new Process("steel_plate", Items.IRON_INGOT, 1, Spd.STEEL_PLATE.get(), 4));
        recipes.add(new Process("nut_bolt", List.of(
                new Material(Items.IRON_NUGGET, 8), new Material(Spd.DARK_ERODED_LIQUID_GOLD.get(), 1)),
                Spd.NUT_BOLT.get(), 1));
        recipes.add(new Process("battery_pack", List.of(
                new Material(Spd.LINGERING_TRACE.get(), 1), new Material(Items.COPPER_INGOT, 4)),
                Spd.BATTERY_PACK.get(), 1));
        recipes.add(new Process("dark_gold_silt", Spd.DARK_GOLD_SILT_ITEM.get(), 1, Items.AIR, 0));
        return List.copyOf(recipes);
    }

    @Persisted
    private String activeProcess = "";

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
        if (!processing && progress == 0 && fuelTime == 0 && getItem(FUEL_SLOT).isEmpty()) return;
        int previousProgress = progress;
        int previousFuelTime = fuelTime;
        boolean previousProcessing = processing;
        Process process = findProcess();
        boolean canProcess = process != null && hasOutputSpace(process);
        if (canProcess && !process.id().equals(activeProcess)) {
            if (!activeProcess.isEmpty()) progress = 0;
            activeProcess = process.id();
        }
        if (fuelTime <= 0 && canProcess && getItem(FUEL_SLOT).is(Items.COAL)) {
            fuelTime = COAL_BURN_TIME;
            getItem(FUEL_SLOT).shrink(1);
        }

        processing = canProcess && fuelTime > 0;
        if (processing) {
            progress++;
            if (progress >= PROCESS_TIME) {
                completeProcess(process);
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

    @Nullable
    private Process findProcess() {
        // 按格子顺序选择配方，缺料的组合不会阻塞后面的完整配方。
        Process first = null;
        for (int slot : INPUTS) {
            ItemStack stack = getItem(slot);
            if (stack.isEmpty()) continue;
            Process process = BY_INPUT.get(stack.getItem());
            if (process == null) continue;
            // 加料时优先完成已开始的批次，不把进度转给另一种配方。
            if (progress > 0 && process.id().equals(activeProcess) && hasMaterials(process)) return process;
            if (first == null && hasMaterials(process)) {
                first = process;
                if (progress == 0) break;
            }
        }
        return first;
    }

    private boolean hasMaterials(Process process) {
        for (Material material : process.inputs()) {
            int needed = material.count();
            for (int slot : INPUTS) {
                ItemStack stack = getItem(slot);
                if (stack.is(material.item())) needed -= stack.getCount();
                if (needed <= 0) break;
            }
            if (needed > 0) return false;
        }
        return true;
    }

    private boolean hasOutputSpace(Process process) {
        // 所有配方都为随机副产物留一个空格，黯金沉泥只产副产物。
        int empty = countEmptyOutputSlots(2);
        if (empty == 0) return false;
        return empty == 2 || !process.hasMainOutput()
                || canMergeInto(new ItemStack(process.output(), process.count()));
    }

    private void completeProcess(Process process) {
        if (process.hasMainOutput() && !insertOutput(new ItemStack(process.output(), process.count()))) return;
        for (Material material : process.inputs()) {
            int needed = material.count();
            for (int slot : INPUTS) {
                ItemStack stack = getItem(slot);
                if (!stack.is(material.item())) continue;
                int amount = Math.min(needed, stack.getCount());
                stack.shrink(amount);
                needed -= amount;
                if (needed == 0) break;
            }
        }
        ItemStack bonus = rollByproduct();
        if (bonus != null && insertOutput(bonus) && !process.hasMainOutput()) {
            SpdAdvancements.awardNearby(level, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                    worldPosition.getZ() + 0.5D, 8.0D, SpdAdvancements.SILT_GAMBLE);
        }
        setChanged();
    }

    /** 输出区还剩几个空槽；只统计到当前判定所需的上限。 */
    private int countEmptyOutputSlots(int limit) {
        int empty = 0;
        for (int slot = OUTPUT_START; slot < OUTPUT_END; slot++) {
            if (getItem(slot).isEmpty() && ++empty >= limit) {
                return empty;
            }
        }
        return empty;
    }

    /** 输出区里有没有能再吃下这一摞的同类堆。 */
    private boolean canMergeInto(ItemStack stack) {
        for (int slot = OUTPUT_START; slot < OUTPUT_END; slot++) {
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
     * <p>抽出来是因为现在有两个调用方（主产物与副产物），而且 {@link #hasOutputSpace(Process)} 的判据也要问
     * 同样的问题（"还塞得下吗"）—— 三处必须用同一套规则，否则会出现"判据说放得下、实际放不下"。</p>
     *
     * @return 是否放下了；返回 {@code false} 表示输出区已满
     */
    private boolean insertOutput(ItemStack stack) {
        for (int slot = OUTPUT_START; slot < OUTPUT_END; slot++) {
            ItemStack output = getItem(slot);
            if (!output.isEmpty()
                    && ItemStack.isSameItemSameComponents(output, stack)
                    && output.getCount() + stack.getCount() <= Math.min(getMaxStackSize(), output.getMaxStackSize())) {
                output.grow(stack.getCount());
                setChanged();
                return true;
            }
        }
        for (int slot = OUTPUT_START; slot < OUTPUT_END; slot++) {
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
        UIElement inputs = new UIElement().layout(layout -> layout.width(58).gapAll(2));
        for (int row = 0; row < 3; row++) {
            UIElement inputRow = new UIElement()
                    .layout(layout -> layout.flexDirection(FlexDirection.ROW).gapAll(2));
            for (int col = 0; col < 3; col++) {
                inputRow.addChild(new ItemSlot(inputSlot(INPUTS[row * 3 + col])));
            }
            inputs.addChild(inputRow);
        }
        ItemSlot fuel = new ItemSlot(inputSlot(FUEL_SLOT)).slotStyle(style -> style
                .slotOverlay(SpriteTexture.of("minecraft:textures/item/coal.png").setColor(0x88FFFFFF))
                .showSlotOverlayOnlyEmpty(true));
        inputs.addChild(fuel.layout(layout -> layout.marginLeft(20)));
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
        if (slot == INPUT_SLOT || (slot >= OUTPUT_END && slot < SLOT_COUNT)) {
            return BY_INPUT.containsKey(stack.getItem());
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
