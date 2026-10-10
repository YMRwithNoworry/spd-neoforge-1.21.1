package com.example.spd.client.compat;

import com.example.spd.Spd;
import com.example.spd.compat.emi.ReactionVesselEmiRecipe;
import com.example.spd.menu.ReactionVesselMenu;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import net.minecraft.world.inventory.Slot;
import java.util.List;

/** EMI 通过原版库存点击协议填充输入，服务端仍校验槽位。 */
public final class ReactionVesselEmiHandler implements StandardRecipeHandler<ReactionVesselMenu> {
    public static void register(EmiRegistry registry) {
        registry.addRecipeHandler(Spd.REACTION_VESSEL_MENU.get(), new ReactionVesselEmiHandler());
    }
    @Override public List<Slot> getInputSources(ReactionVesselMenu menu) {
        return menu.slots;
    }
    @Override public List<Slot> getCraftingSlots(ReactionVesselMenu menu) {
        return List.of(menu.slots.get(0));
    }
    @Override public boolean supportsRecipe(EmiRecipe recipe) {
        return recipe instanceof ReactionVesselEmiRecipe;
    }
}
