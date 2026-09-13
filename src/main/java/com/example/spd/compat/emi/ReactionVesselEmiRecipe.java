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
 * {@link DarkErosionReactionVesselBlockEntity#ORE_OUTPUT_CHANCE}、
 * {@link DarkErosionReactionVesselBlockEntity#THORNS_PER_CONDENSATE}、
 * {@link DarkErosionReactionVesselBlockEntity#oreOutputs()}）映射成 EMI 配方，避免出现第二份会漂移的硬编码。</p>
 *
 * <p>布局是「输入格 → 箭头 → 产出格网格」+ 下方若干行说明文字；黯金沉泥那条有 7 种可能产出，
 * 用 4 列的网格排版，并在每个产出格上标注单种概率。</p>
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

    /** 追加到每个产出格提示里的文字（例如单种矿石的概率）；没有则为 null。 */
    @Nullable
    private final Component outputTooltip;

    private ReactionVesselEmiRecipe(
            ResourceLocation id,
            EmiRecipeCategory category,
            EmiIngredient input,
            List<EmiStack> outputs,
            List<Component> notes,
            @Nullable Component outputTooltip) {
        this.id = id;
        this.category = category;
        this.input = input;
        this.outputs = List.copyOf(outputs);
        this.notes = List.copyOf(notes);
        this.outputTooltip = outputTooltip;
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
                "grudge_condensate",
                Spd.GRUDGE_THORNS_ITEM.get(),
                DarkErosionReactionVesselBlockEntity.THORNS_PER_CONDENSATE,
                Spd.GRUDGE_CONDENSATE.get()));
        recipes.add(oreRoll(category));
        return recipes;
    }

    /** 一种输入 → 一种产出的普通配方。 */
    private static EmiRecipe single(
            EmiRecipeCategory category, String slug, Item input, int inputCount, Item output) {
        return new ReactionVesselEmiRecipe(
                id(slug),
                category,
                EmiStack.of(input, inputCount),
                List.of(EmiStack.of(output)),
                commonNotes(),
                null);
    }

    /**
     * 黯金沉泥：30% 概率产出 7 种模组矿石中的 1 种（等概率），70% 无产出。
     */
    private static EmiRecipe oreRoll(EmiRecipeCategory category) {
        List<Item> ores = DarkErosionReactionVesselBlockEntity.oreOutputs();
        List<EmiStack> outputs = new ArrayList<>(ores.size());
        for (Item ore : ores) {
            outputs.add(EmiStack.of(ore));
        }
        float eachChance = DarkErosionReactionVesselBlockEntity.ORE_OUTPUT_CHANCE / ores.size();

        List<Component> notes = new ArrayList<>();
        notes.add(Component.translatable(
                "emi.spd.reaction_vessel.chance", percent(DarkErosionReactionVesselBlockEntity.ORE_OUTPUT_CHANCE)));
        notes.add(Component.translatable("emi.spd.reaction_vessel.nothing"));
        notes.addAll(commonNotes());

        return new ReactionVesselEmiRecipe(
                id("dark_gold_silt"),
                category,
                EmiStack.of(Spd.DARK_GOLD_SILT_ITEM.get()),
                outputs,
                notes,
                Component.translatable("emi.spd.reaction_vessel.each", percent(eachChance)));
    }

    private static List<Component> commonNotes() {
        return List.of(
                Component.translatable(
                        "emi.spd.reaction_vessel.time",
                        DarkErosionReactionVesselBlockEntity.PROCESS_TIME / 20),
                Component.translatable("emi.spd.reaction_vessel.fuel"));
    }

    private static ResourceLocation id(String slug) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "reaction_vessel/" + slug);
    }

    private static String percent(float ratio) {
        return Math.round(ratio * 100.0F) + "%";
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
            if (this.outputTooltip != null) {
                slot.appendTooltip(this.outputTooltip);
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
