package com.example.spd.compat.emi;

import com.example.spd.Spd;
import com.example.spd.block.entity.DarkErosionReactionVesselBlockEntity;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * 怨蚀反应釜的一条加工配方，供 EMI 展示。
 *
 * <p>反应釜的加工表是<b>硬编码在方块实体里</b>的（没有走原版的 {@code RecipeType}），所以 EMI 默认
 * 看不到它。这里把同一份数据（{@link DarkErosionReactionVesselBlockEntity#PROCESS_TIME}、
 * {@link DarkErosionReactionVesselBlockEntity#BYPRODUCT_CHANCE}、
 * {@link DarkErosionReactionVesselBlockEntity#DIAMOND_CHANCE}、
 * {@link DarkErosionReactionVesselBlockEntity#NETHERITE_CHANCE}、
 * {@link DarkErosionReactionVesselBlockEntity#THORNS_PER_CONDENSATE}、
 * {@link DarkErosionReactionVesselBlockEntity#commonByproducts()}、
 * {@link DarkErosionReactionVesselBlockEntity#vanillaRawOres()}）映射成 EMI 配方，
 * 避免出现第二份会漂移的硬编码。</p>
 *
 * <p>布局是「输入格 → 箭头 → 产出格网格」+ 下方若干行说明文字，用 4 列的网格排版，并在每个产出格上
 * 标注它自己的概率与数量。<b>反应釜的每条配方都会附赠副产物</b>，所以普通配方是"1 个主产物 + 13 种
 * 可能的副产物"（2 种稀有 + 11 种常见），黯金沉泥那条则整条都是副产物。</p>
 */
public final class ReactionVesselEmiRecipe implements EmiRecipe {

    private static final int PAD = 5;
    private static final int SLOT = 18;
    private static final int GAP = 2;
    private static final int ARROW_WIDTH = 24;
    private static final int ARROW_HEIGHT = 17;
    private static final int OUTPUTS_PER_ROW = 4;
    private static final int LINE_HEIGHT = 10;

    /** EMI 的填充箭头按毫秒计时，而加工时间以 tick 计（对齐 EMI 自带熔炉配方的写法）。 */
    private static final int MILLIS_PER_TICK = 50;

    private final ResourceLocation id;
    private final EmiRecipeCategory category;
    private final EmiIngredient input;
    private final List<EmiStack> outputs;
    private final List<Component> notes;

    /**
     * 与 {@link #outputs} 一一对应的产出格提示（例如该种副产物的概率与数量）。
     *
     * <p>黯金沉泥的产出分三档概率（钻石 5% / 下界合金锭 1% / 常见每种约 6.7%），所以提示必须
     * 逐格给，不能再像以前那样整条配方共用一条。空列表表示不挂提示。</p>
     */
    private final List<Component> outputTooltips;

    private ReactionVesselEmiRecipe(
            ResourceLocation id,
            EmiRecipeCategory category,
            EmiIngredient input,
            List<EmiStack> outputs,
            List<Component> notes,
            List<Component> outputTooltips) {
        this.id = id;
        this.category = category;
        this.input = input;
        this.outputs = List.copyOf(outputs);
        this.notes = List.copyOf(notes);
        this.outputTooltips = List.copyOf(outputTooltips);
    }

    /**
     * 反应釜的全部配方。顺序与方块实体里的判断顺序一致。
     */
    public static List<EmiRecipe> createAll(EmiRecipeCategory category) {
        List<EmiRecipe> recipes = new ArrayList<>();
        recipes.add(single(
                category,
                "dark_eroded_liquid_gold",
                Spd.DARK_ERODED_LIQUID_GOLD_RAW.get(),
                1,
                Spd.DARK_ERODED_LIQUID_GOLD.get()));
        recipes.add(single(
                category,
                "grudge_forged_powder",
                Spd.GRUDGE_CONDENSATE.get(),
                1,
                Spd.GRUDGE_FORGED_POWDER.get()));
        recipes.add(single(
                category,
                "lightning_salt_crystal",
                Spd.SALT_CRYSTAL.get(),
                DarkErosionReactionVesselBlockEntity.SALT_PER_LIGHTNING_CRYSTAL,
                Spd.LIGHTNING_SALT_CRYSTAL.get()));
        recipes.add(single(
                category,
                "grudge_condensate",
                Spd.GRUDGE_THORNS_ITEM.get(),
                DarkErosionReactionVesselBlockEntity.THORNS_PER_CONDENSATE,
                Spd.GRUDGE_CONDENSATE.get()));
        // 原版粗矿物：粗铁 / 粗铜 / 粗金 → 对应锭。顺序与概率都从方块实体那张表来，
        // 配方 id 直接用原版注册名（spd:/reaction_vessel/raw_iron 等），加新粗矿物不用改这里。
        for (Map.Entry<Item, Item> rawOre : DarkErosionReactionVesselBlockEntity.vanillaRawOres()) {
            recipes.add(single(
                    category,
                    BuiltInRegistries.ITEM.getKey(rawOre.getKey()).getPath(),
                    rawOre.getKey(),
                    1,
                    rawOre.getValue()));
        }
        recipes.add(byproductRoll(category));
        return recipes;
    }

    /**
     * 一种输入 → 一种主产出的普通配方。
     *
     * <p>主产物是必出的，但反应釜的<b>所有配方</b>都会额外掷一次副产物（见
     * {@link DarkErosionReactionVesselBlockEntity#BYPRODUCT_CHANCE}），所以产出格里主产物排第一、
     * 后面跟着 13 种可能的副产物，靠逐格提示区分"必定产出"与"附赠"。</p>
     */
    private static EmiRecipe single(
            EmiRecipeCategory category, String slug, Item input, int inputCount, Item output) {
        List<EmiStack> outputs = new ArrayList<>();
        List<Component> outputTooltips = new ArrayList<>();
        outputs.add(EmiStack.of(output));
        outputTooltips.add(Component.translatable("emi.spd.reaction_vessel.main_output"));
        appendByproducts(outputs, outputTooltips);

        List<Component> notes = new ArrayList<>();
        notes.add(Component.translatable(
                "emi.spd.reaction_vessel.bonus_chance",
                percent(DarkErosionReactionVesselBlockEntity.BYPRODUCT_CHANCE)));
        notes.addAll(commonNotes());

        return new ReactionVesselEmiRecipe(
                id(slug), category, EmiStack.of(input, inputCount), outputs, notes, outputTooltips);
    }

    /**
     * 黯金沉泥：80% 概率产出下列副产物中的 1 种，20% 无产出。
     *
     * <p>出货之后再分三档：钻石 5%、下界合金锭 1%（两种都只出 1 个），其余 74% 由 11 种常见副产物
     * 平分（每种约 6.7%，每次 1～2 个）。稀有那两种排在最前面，概率与常见档不同，因此每个产出格
     * 挂自己的提示，而不是整条配方共用一条。</p>
     */
    private static EmiRecipe byproductRoll(EmiRecipeCategory category) {
        List<EmiStack> outputs = new ArrayList<>();
        List<Component> outputTooltips = new ArrayList<>();
        appendByproducts(outputs, outputTooltips);

        List<Component> notes = new ArrayList<>();
        notes.add(Component.translatable(
                "emi.spd.reaction_vessel.chance", percent(DarkErosionReactionVesselBlockEntity.BYPRODUCT_CHANCE)));
        notes.add(Component.translatable("emi.spd.reaction_vessel.nothing"));
        notes.addAll(commonNotes());

        return new ReactionVesselEmiRecipe(
                id("dark_gold_silt"),
                category,
                EmiStack.of(Spd.DARK_GOLD_SILT_ITEM.get()),
                outputs,
                notes,
                outputTooltips);
    }

    /**
     * 把副产物（2 种稀有 + 11 种常见）追加到产出格里，并逐格标注它自己的概率与数量。
     *
     * <p>黯金沉泥那条整条都是副产物，其余配方则是"主产物 + 这一组"，所以抽出来共用，
     * 保证两边的概率文字与 {@link DarkErosionReactionVesselBlockEntity} 里的常量永远同源。</p>
     */
    private static void appendByproducts(List<EmiStack> outputs, List<Component> tooltips) {
        List<Item> commons = DarkErosionReactionVesselBlockEntity.commonByproducts();
        float eachCommonChance = DarkErosionReactionVesselBlockEntity.COMMON_BYPRODUCT_CHANCE / commons.size();
        addRare(outputs, tooltips, DarkErosionReactionVesselBlockEntity.DIAMOND_BYPRODUCT,
                DarkErosionReactionVesselBlockEntity.DIAMOND_CHANCE);
        addRare(outputs, tooltips, DarkErosionReactionVesselBlockEntity.NETHERITE_BYPRODUCT,
                DarkErosionReactionVesselBlockEntity.NETHERITE_CHANCE);
        for (Item common : commons) {
            outputs.add(EmiStack.of(common));
            tooltips.add(Component.translatable(
                    "emi.spd.reaction_vessel.each_range", percent(eachCommonChance)));
        }
    }

    /** 追加一种“稀有副产物”的产出格与它的概率提示。 */
    private static void addRare(
            List<EmiStack> outputs, List<Component> tooltips, Item item, float chance) {
        outputs.add(EmiStack.of(item));
        tooltips.add(Component.translatable("emi.spd.reaction_vessel.rare", percent(chance)));
    }

    private static List<Component> commonNotes() {
        return List.of(
                Component.translatable(
                        "emi.spd.reaction_vessel.time",
                        DarkErosionReactionVesselBlockEntity.PROCESS_TIME / 20),
                Component.translatable("emi.spd.reaction_vessel.fuel"));
    }

    private static ResourceLocation id(String slug) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "/reaction_vessel/" + slug);
    }

    /**
     * 把概率写成百分比文字。
     *
     * <p>11 种常见副产物平分 74% 是 6.7272…%，四舍五入会滑成「7%」（乘起来对不上 74%），
     * 所以不能整除的档位保留一位小数。</p>
     */
    private static String percent(float ratio) {
        float pct = ratio * 100.0F;
        return Math.abs(pct - Math.round(pct)) < 0.05F
                ? Math.round(pct) + "%"
                : String.format(java.util.Locale.ROOT, "%.1f%%", pct);
    }

    // ---------- EmiRecipe ----------

    @Override
    public EmiRecipeCategory getCategory() {
        return this.category;
    }

    @Override
    public ResourceLocation getId() {
        return this.id;
    }

    @Override
    public List<EmiIngredient> getInputs() {
        return List.of(this.input);
    }

    /** 煤炭是燃料，不随配方消耗，因此按“催化剂”呈现。 */
    @Override
    public List<EmiIngredient> getCatalysts() {
        return List.of(EmiStack.of(Items.COAL));
    }

    @Override
    public List<EmiStack> getOutputs() {
        return this.outputs;
    }

    @Override
    public int getDisplayWidth() {
        int columns = Math.min(this.outputs.size(), OUTPUTS_PER_ROW);
        return PAD + SLOT + GAP + ARROW_WIDTH + GAP + gridWidth(columns) + PAD;
    }

    @Override
    public int getDisplayHeight() {
        return PAD + contentHeight() + notesHeight() + PAD;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        int contentHeight = contentHeight();
        // 输入格与箭头在内容区里垂直居中。
        widgets.addSlot(this.input, PAD, PAD + (contentHeight - SLOT) / 2);

        int arrowX = PAD + SLOT + GAP;
        widgets.addFillingArrow(
                arrowX,
                PAD + (contentHeight - ARROW_HEIGHT) / 2,
                DarkErosionReactionVesselBlockEntity.PROCESS_TIME * MILLIS_PER_TICK);

        int outputsX = arrowX + ARROW_WIDTH + GAP;
        for (int i = 0; i < this.outputs.size(); i++) {
            int column = i % OUTPUTS_PER_ROW;
            int row = i / OUTPUTS_PER_ROW;
            SlotWidget slot = widgets.addSlot(
                    this.outputs.get(i), outputsX + column * (SLOT + GAP), PAD + row * (SLOT + GAP));
            if (i < this.outputTooltips.size()) {
                slot.appendTooltip(this.outputTooltips.get(i));
            }
        }

        int noteY = PAD + contentHeight + GAP;
        int noteWidth = getDisplayWidth() - PAD * 2;
        for (Component note : this.notes) {
            widgets.addText(note, PAD, noteY, noteWidth, false);
            noteY += LINE_HEIGHT;
        }
    }

    private int contentHeight() {
        int rows = (this.outputs.size() + OUTPUTS_PER_ROW - 1) / OUTPUTS_PER_ROW;
        return Math.max(SLOT, Math.max(ARROW_HEIGHT, gridHeight(rows)));
    }

    private int notesHeight() {
        return this.notes.isEmpty() ? 0 : GAP + this.notes.size() * LINE_HEIGHT;
    }

    private static int gridWidth(int cells) {
        return cells <= 0 ? 0 : cells * SLOT + (cells - 1) * GAP;
    }

    private static int gridHeight(int rows) {
        return rows <= 0 ? 0 : rows * SLOT + (rows - 1) * GAP;
    }
}
