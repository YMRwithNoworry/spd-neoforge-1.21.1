package com.example.spd.item;

import com.example.spd.Spd;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

public enum GrudgeToolTier implements Tier {
    INSTANCE;

    @Override
    public int getUses() {
        return 250;
    }

    @Override
    public float getSpeed() {
        return 14.4F;
    }

    @Override
    public float getAttackDamageBonus() {
        return 2.0F;
    }

    @Override
    public TagKey<Block> getIncorrectBlocksForDrops() {
        return BlockTags.INCORRECT_FOR_IRON_TOOL;
    }

    @Override
    public int getEnchantmentValue() {
        return 14;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(Spd.GRUDGE_FORGED_INGOT.get());
    }
}
