package com.example.spd.compat.emi;

import com.example.spd.Spd;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.resources.ResourceLocation;

/**
 * SPD 的 EMI 插件。
 *
 * <p>本模组的普通配方（{@code data/spd/recipe/} 下的 10 个合成/烧炼配方）都是原版配方类型，
 * EMI 会自动读取，不需要这里做任何事。真正需要适配的只有<b>怨蚀反应釜</b>：它的加工表硬编码在
 * {@code DarkErosionReactionVesselBlockEntity} 里，没有登记成原版 {@code RecipeType}，
 * 因此 EMI 默认完全看不到它。</p>
 *
 * <p>本类通过 EMI 的 {@link EmiEntrypoint} 注解被发现；EMI 是可选依赖（见
 * {@code build.gradle} 的 {@code compileOnly}/{@code localRuntime}），没装 EMI 时这个类不会被加载。</p>
 *
 * <p>关于把物品放进反应釜：LDLib2 自己的 EMI 插件已经为所有 ModularUI 界面注册了通用的
 * 「从 EMI 拖拽物品到槽位」处理器（{@code ModularUIEMIHandlers.DRAG_DROP_HANDLER}），
 * 反应釜界面因此天然支持拖放，无需本插件重复实现。</p>
 */
@EmiEntrypoint
public class SpdEmiPlugin implements EmiPlugin {

    /** 类别 ID；EMI 会把显示名解析成 {@code emi.category.spd.reaction_vessel} 这个语言键。 */
    public static final ResourceLocation REACTION_VESSEL_ID =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "reaction_vessel");

    private static final EmiRecipeCategory REACTION_VESSEL =
            new EmiRecipeCategory(REACTION_VESSEL_ID, EmiStack.of(Spd.DARK_EROSION_REACTION_VESSEL_ITEM.get()));

    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(REACTION_VESSEL);
        // 让 EMI 知道“这个配方是在反应釜里做的”：对着反应釜按 R/U 就能查到它的配方。
        registry.addWorkstation(REACTION_VESSEL, EmiStack.of(Spd.DARK_EROSION_REACTION_VESSEL_ITEM.get()));
        for (EmiRecipe recipe : ReactionVesselEmiRecipe.createAll(REACTION_VESSEL)) {
            registry.addRecipe(recipe);
        }
    }
}
