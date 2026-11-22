package com.example.spd.item;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

final class WeaponSocketRecipe extends CustomRecipe {
    WeaponSocketRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return findSocketing(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Socketing socketing = findSocketing(input);
        if (socketing == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = socketing.weapon().copyWithCount(1);
        result.set(WeaponSocket.CRYSTAL.get(), socketing.crystal());
        return result;
    }

    private static Socketing findSocketing(CraftingInput input) {
        if (input.ingredientCount() != 2) {
            return null;
        }
        ItemStack weapon = ItemStack.EMPTY;
        SocketCrystal crystal = null;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) {
                continue;
            }
            SocketCrystal loose = SocketCrystalItem.fromStack(stack);
            if (crystal == null && loose != null) {
                crystal = loose;
            } else if (weapon.isEmpty() && stack.is(WeaponSocket.SOCKETABLE)
                    && loose == null && WeaponSocket.crystal(stack) == null) {
                weapon = stack;
            } else {
                return null;
            }
        }
        return crystal != null && !weapon.isEmpty() ? new Socketing(weapon, crystal) : null;
    }

    private record Socketing(ItemStack weapon, SocketCrystal crystal) {
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return WeaponSocket.SOCKET_RECIPE.get();
    }
}
