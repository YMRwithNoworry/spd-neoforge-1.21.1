package com.example.spd.item;

import com.example.spd.Spd;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class WeaponSocket {
    static final TagKey<Item> SOCKETABLE = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "socketable_weapons"));
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Spd.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Spd.MOD_ID);
    static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ADAPTATION_BREAKER =
            COMPONENTS.register("adaptation_breaker", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL).build());
    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<WeaponSocketRecipe>> SOCKET_RECIPE =
            RECIPES.register("weapon_socket", () -> new SimpleCraftingRecipeSerializer<>(WeaponSocketRecipe::new));

    private WeaponSocket() {
    }

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        RECIPES.register(bus);
    }

    public static boolean breaksAdaptation(ItemStack stack) {
        return stack != null && stack.getOrDefault(ADAPTATION_BREAKER.get(), false);
    }

    public static boolean breaksAdaptation(DamageSource source) {
        return (source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)) && source.isDirect()
                && breaksAdaptation(source.getWeaponItem());
    }

    @SubscribeEvent
    public static void addTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (breaksAdaptation(stack)) {
            event.getToolTip().add(Component.translatable("item.spd.socket.adaptation_breaker")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else if (stack.is(Spd.ADAPTATION_BREAKER_CRYSTAL.get())) {
            event.getToolTip().add(Component.translatable("item.spd.adaptation_breaker_crystal.desc")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
