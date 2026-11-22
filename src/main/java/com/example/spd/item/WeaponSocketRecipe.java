package com.example.spd.item;

import com.example.spd.Spd;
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
        return !findWeapon(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack weapon = findWeapon(input);
        if (weapon.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = weapon.copyWithCount(1);
        result.set(WeaponSocket.ADAPTATION_BREAKER.get(), true);
        return result;
    }

    private static ItemStack findWeapon(CraftingInput input) {
        if (input.ingredientCount() != 2) {
            return ItemStack.EMPTY;
        }
        ItemStack weapon = ItemStack.EMPTY;
        boolean hasCrystal = false;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) {
                continue;
            }
            if (!hasCrystal && stack.is(Spd.ADAPTATION_BREAKER_CRYSTAL.get())) {
                hasCrystal = true;
            } else if (weapon.isEmpty() && stack.is(WeaponSocket.SOCKETABLE)
                    && !WeaponSocket.breaksAdaptation(stack)) {
                weapon = stack;
            } else {
                return ItemStack.EMPTY;
            }
        }
        return hasCrystal ? weapon : ItemStack.EMPTY;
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
