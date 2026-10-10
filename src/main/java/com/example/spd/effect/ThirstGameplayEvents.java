package com.example.spd.effect;

import com.example.spd.Spd;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class ThirstGameplayEvents {
    private ThirstGameplayEvents() {
    }

    @SubscribeEvent
    public static void onUseItem(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player
                && isThirsty(player)
                && isBlockedUse(event.getItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUsingItem(LivingEntityUseItemEvent.Tick event) {
        if (event.getEntity() instanceof Player player
                && isThirsty(player)
                && isBlockedUse(event.getItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (isThirsty(event.getEntity()) && isBlockedUse(event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!isThirsty(event.getEntity())) {
            return;
        }

        ItemStack heldItem = event.getItemStack();
        Block clickedBlock = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (clickedBlock instanceof CakeBlock || clickedBlock instanceof CandleCakeBlock) {
            event.setCanceled(true);
        } else if (isTool(heldItem)) {
            event.setUseItem(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (isThirsty(event.getEntity()) && isTool(event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (isThirsty(event.getEntity()) && isTool(event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (isThirsty(event.getEntity()) && isTool(event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (isThirsty(event.getEntity()) && isTool(event.getEntity().getMainHandItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (isThirsty(event.getEntity()) && isTool(event.getEntity().getMainHandItem())) {
            event.setCanceled(true);
        }
    }

    private static boolean isThirsty(Player player) {
        return player.hasEffect(Spd.THIRST.get());
    }

    private static boolean isBlockedUse(ItemStack stack) {
        return stack.isEdible() || isTool(stack);
    }

    private static boolean isTool(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.DiggerItem || stack.getItem() instanceof net.minecraft.world.item.SwordItem || stack.getItem() instanceof net.minecraft.world.item.ShearsItem
                || stack.getItem() instanceof ProjectileWeaponItem
                || stack.is(Items.FISHING_ROD)
                || stack.is(Items.FLINT_AND_STEEL)
                || stack.is(Items.BRUSH)
                || stack.is(Items.SPYGLASS)
                || stack.is(Items.SHIELD);
    }
}
